/*
 * Nghiệp vụ hồ sơ của người dân: tạo nháp, lưu tờ khai, nộp, xem (DD-API-CIT-002, 003, 007..009). Hồ sơ của người
 * khác trả 404 như không tồn tại (chống IDOR); chỉ DRAFT mới sửa/nộp được; khi nộp khóa dòng hồ sơ để không nộp
 * hai lần. Không log formData.
 */
package vn.tthc.citizen.service;

import jakarta.persistence.criteria.Predicate;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import vn.tthc.citizen.domain.HoSo;
import vn.tthc.citizen.domain.HoSoStatus;
import vn.tthc.citizen.domain.LichSuHoSo;
import vn.tthc.citizen.domain.NguoiDung;
import vn.tthc.citizen.domain.ThuTuc;
import vn.tthc.citizen.repo.HoSoRepository;
import vn.tthc.citizen.repo.LichSuHoSoRepository;
import vn.tthc.citizen.repo.NguoiDungRepository;
import vn.tthc.citizen.repo.TepHoSoRepository;
import vn.tthc.citizen.repo.ThuTucRepository;
import vn.tthc.citizen.security.CurrentUser;
import vn.tthc.citizen.web.ApiException;
import vn.tthc.citizen.web.HoSoDtos.ApplicationDetail;
import vn.tthc.citizen.web.HoSoDtos.ApplicationSummary;
import vn.tthc.citizen.web.HoSoDtos.DocumentInfo;
import vn.tthc.citizen.web.HoSoDtos.EventInfo;
import vn.tthc.citizen.web.HoSoDtos.PageResult;

@Service
public class HoSoService {

    public static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private static final Locale VI = Locale.forLanguageTag("vi");
    private static final Logger log = LoggerFactory.getLogger(HoSoService.class);

    private final HoSoRepository applications;
    private final TepHoSoRepository documents;
    private final LichSuHoSoRepository events;
    private final ThuTucRepository procedures;
    private final NguoiDungRepository users;
    private final MaHoSoGenerator codeGenerator;
    private final HanGiaiQuyetCalculator dueDates;
    private final ObjectMapper mapper;
    private final MessageSource messages;
    private final Clock clock;
    private final DienSanService prefill;

    public HoSoService(HoSoRepository applications, TepHoSoRepository documents,
                       LichSuHoSoRepository events, ThuTucRepository procedures,
                       NguoiDungRepository users, MaHoSoGenerator codeGenerator,
                       HanGiaiQuyetCalculator dueDates, ObjectMapper mapper, MessageSource messages, Clock clock,
                       DienSanService prefill) {
        this.applications = applications;
        this.documents = documents;
        this.events = events;
        this.procedures = procedures;
        this.users = users;
        this.codeGenerator = codeGenerator;
        this.dueDates = dueDates;
        this.mapper = mapper;
        this.messages = messages;
        this.clock = clock;
        this.prefill = prefill;
    }

    @Transactional(timeout = 5)
    public ApplicationDetail create(String procedureCode, JsonNode formData) {
        Map<String, String> fields = new LinkedHashMap<>();
        String code = procedureCode == null ? "" : procedureCode.trim();
        if (code.isEmpty()) {
            fields.put("procedureCode", msg("MSG-E008", "thủ tục"));
        }
        boolean noData = formData == null || formData.isNull();
        if (!noData && !formData.isObject()) {
            fields.put("formData", msg("MSG-E002", "Dữ liệu tờ khai"));
        }
        if (!fields.isEmpty()) {
            throw ApiException.invalidFields(fields);
        }

        ThuTuc procedure = procedures.findByCode(code).filter(ThuTuc::isActive)
                .orElseThrow(() -> ApiException.of(HttpStatus.NOT_FOUND, "MSG-E010", "thủ tục"));

        UUID userId = CurrentUser.id();
        Instant now = clock.instant();
        ObjectNode data0 = noData ? mapper.createObjectNode() : ((ObjectNode) formData).deepCopy();
        prefill.applyLocks(procedure, data0, userId);
        String data = mapper.writeValueAsString(data0);
        HoSo app = applications.save(HoSo.draft(procedure, userId, data, now));
        events.save(LichSuHoSo.of(app.getId(), userId, LichSuHoSo.CREATE, null, HoSoStatus.DRAFT, now));

        log.info("application.created id={}", app.getId());
        return toDetail(app);
    }

    @Transactional(timeout = 5)
    public ApplicationDetail update(UUID id, JsonNode formData) {
        if (formData == null || formData.isNull()) {
            throw ApiException.invalidFields(Map.of("formData", msg("MSG-E001", "Dữ liệu tờ khai")));
        }
        if (!formData.isObject()) {
            throw ApiException.invalidFields(Map.of("formData", msg("MSG-E002", "Dữ liệu tờ khai")));
        }
        HoSo app = findMine(id);
        requireDraft(app);
        ObjectNode data = ((ObjectNode) formData).deepCopy();
        prefill.applyLocks(app.getProcedure(), data, CurrentUser.id());
        app.updateFormData(mapper.writeValueAsString(data), CurrentUser.id(), clock.instant());
        return toDetail(app);
    }

    @Transactional(timeout = 5)
    public ApplicationDetail submit(UUID id) {
        UUID userId = CurrentUser.id();

        HoSo app = applications.findForUpdate(id, userId)
                .orElseThrow(() -> ApiException.of(HttpStatus.NOT_FOUND, "MSG-E010", "hồ sơ"));
        requireDraft(app);

        Set<String> attached = documents.findDocCodes(app.getId());
        Map<String, String> missing = new LinkedHashMap<>();
        for (JsonNode doc : mapper.readTree(app.getProcedure().getRequiredDocuments())) {
            String docCode = doc.path("code").asString();
            if (doc.path("required").asBoolean(false) && !attached.contains(docCode)) {
                missing.put(docCode, msg("MSG-E016", doc.path("name").asString()));
            }
        }
        if (!missing.isEmpty()) {
            log.info("application.submit.missingDocs id={} count={}", app.getId(), missing.size());
            throw ApiException.of(HttpStatus.BAD_REQUEST, "MSG-E015").withFields(missing);
        }

        Instant now = clock.instant();
        LocalDate today = LocalDate.ofInstant(now, ZONE);
        HoSoStatus prevStatus = app.getStatus();
        String code = (app.getCode() != null && !app.getCode().isBlank())
                ? app.getCode()
                : codeGenerator.next(today, userId);
        LocalDate dueDate = dueDates.dueDate(today, app.getProcedure().getProcessingDays());
        ObjectNode data = (ObjectNode) mapper.readTree(app.getFormData());
        prefill.applyLocks(app.getProcedure(), data, userId);
        app.updateFormData(mapper.writeValueAsString(data), userId, now);
        app.submit(code, dueDate, userId, now);

        events.save(LichSuHoSo.of(app.getId(), userId, LichSuHoSo.SUBMIT,
                prevStatus, HoSoStatus.SUBMITTED, now));

        log.info("application.submitted id={} code={}", app.getId(), code);
        return toDetail(app);
    }

    @Transactional(readOnly = true, timeout = 5)
    public PageResult<ApplicationSummary> listMine(HoSoStatus status, String procedureCode, String code,
                                                   int page, int size) {
        UUID userId = CurrentUser.id();
        Specification<HoSo> spec = (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            where.add(cb.equal(root.get("applicantId"), userId));
            if (status != null) {
                where.add(cb.equal(root.get("status"), status));
            }
            if (procedureCode != null) {
                where.add(cb.equal(root.join("procedure").get("code"), procedureCode));
            }
            if (code != null) {
                where.add(cb.equal(root.get("code"), code));
            }
            return cb.and(where.toArray(Predicate[]::new));
        };
        Sort sort = Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by("id"));
        Page<HoSo> result = applications.findAll(spec, PageRequest.of(page, size, sort));
        List<ApplicationSummary> items = result.getContent().stream()
                .map(a -> new ApplicationSummary(a.getId(), a.getCode(), a.getProcedure().getCode(),
                        a.getProcedure().getName(), a.getStatus(), a.getSubmittedAt(), a.getDueDate(),
                        a.getCreatedAt(), a.getUpdatedAt()))
                .toList();
        return new PageResult<>(items, page, size, result.getTotalElements(), result.getTotalPages());
    }

    @Transactional(readOnly = true, timeout = 5)
    public ApplicationDetail getMine(UUID id) {
        return toDetail(findMine(id));
    }

    public HoSo findMine(UUID id) {
        return applications.findByIdAndApplicantId(id, CurrentUser.id())
                .orElseThrow(() -> ApiException.of(HttpStatus.NOT_FOUND, "MSG-E010", "hồ sơ"));
    }

    public static void requireDraft(HoSo app) {
        if (app.getStatus() != HoSoStatus.DRAFT && app.getStatus() != HoSoStatus.NEED_SUPPLEMENT) {
            throw ApiException.of(HttpStatus.CONFLICT, "MSG-E011");
        }
    }

    ApplicationDetail toDetail(HoSo a) {
        ThuTuc p = a.getProcedure();
        List<DocumentInfo> docs = documents.findByApplicationIdOrderByUploadedAtAscIdAsc(a.getId()).stream()
                .map(TepHoSoService::toInfo).toList();
        List<LichSuHoSo> evs = events.findByApplicationIdOrderByCreatedAtAscIdAsc(a.getId());
        Map<UUID, String> actorNames = users.findAllById(evs.stream().map(LichSuHoSo::getActorId).toList())
                .stream().collect(Collectors.toMap(NguoiDung::getId, NguoiDung::getFullName, (x, y) -> x));
        List<EventInfo> history = evs.stream()
                .map(e -> new EventInfo(e.getAction(), e.getFromStatus(), e.getToStatus(),
                        actorNames.get(e.getActorId()), e.getComment(), e.getCreatedAt()))
                .toList();
        return new ApplicationDetail(a.getId(), a.getCode(), a.getStatus(), p.getCode(), p.getName(),
                p.getProcessingDays(), a.getFormVersion(), mapper.readTree(p.getFormSchema()),
                mapper.readTree(p.getRequiredDocuments()), mapper.readTree(a.getFormData()),
                a.getOfficerNote(),
                a.getSubmittedAt(), a.getDueDate(), a.getCreatedAt(), a.getUpdatedAt(), docs, history);
    }

    private String msg(String code, Object... args) {
        return messages.getMessage(code, args, VI);
    }
}
