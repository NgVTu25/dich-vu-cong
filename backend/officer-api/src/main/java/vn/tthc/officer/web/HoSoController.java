/* Hồ sơ phía cán bộ: API-OFF-001, 002, 004, 008, 009, 010. Quyền OFFICER/ADMIN do SecurityConfig kiểm tra. */
package vn.tthc.officer.web;

import java.nio.charset.StandardCharsets;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.MessageSource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.tthc.officer.domain.HoSoStatus;
import vn.tthc.officer.service.TraCuuHoSoService;
import vn.tthc.officer.service.XuLyHoSoService;
import vn.tthc.officer.web.HoSoDtos.ApplicationDetail;
import vn.tthc.officer.web.HoSoDtos.ApplicationRow;
import vn.tthc.officer.web.HoSoDtos.AutoRejectApplicationsResponse;
import vn.tthc.officer.web.HoSoDtos.DecisionRequest;
import vn.tthc.officer.web.HoSoDtos.Download;
import vn.tthc.officer.web.Params.PageResult;

@RestController
@RequestMapping("/api/applications")
public class HoSoController {

    private static final int NOTE_MAX_LENGTH = 1000;
    private static final EnumSet<HoSoStatus> LISTABLE = EnumSet.complementOf(EnumSet.of(HoSoStatus.DRAFT));

    private final TraCuuHoSoService applications;
    private final XuLyHoSoService processing;
    private final MessageSource messages;

    public HoSoController(TraCuuHoSoService applications, XuLyHoSoService processing, MessageSource messages) {
        this.applications = applications;
        this.processing = processing;
        this.messages = messages;
    }

    @GetMapping
    public PageResult<ApplicationRow> list(@RequestParam(required = false) String status,
                                           @RequestParam(required = false) String page,
                                           @RequestParam(required = false) String size) {
        Map<String, String> fields = new LinkedHashMap<>();
        HoSoStatus st = status != null && "ALL".equalsIgnoreCase(status.trim())
                ? null
                : Params.enumParam(status, HoSoStatus.SUBMITTED, LISTABLE, HoSoStatus.class,
                        "status", "Trạng thái", fields, messages);
        int p = Params.intParam(page, 0, 0, Integer.MAX_VALUE, "page", "Trang", fields, messages);
        int s = Params.intParam(size, 20, 1, 100, "size", "Số dòng", fields, messages);
        if (!fields.isEmpty()) {
            throw ApiException.invalidFields(fields);
        }
        return applications.list(st, p, s);
    }

    @GetMapping("/{id}")
    public ApplicationDetail get(@PathVariable String id) {
        return applications.get(Params.uuid(id, "hồ sơ"));
    }

    @GetMapping("/{id}/documents/{docId}")
    public ResponseEntity<byte[]> download(@PathVariable String id, @PathVariable String docId) {
        UUID appId = Params.uuid(id, "tệp đính kèm");
        UUID documentId = Params.uuid(docId, "tệp đính kèm");
        Download d = applications.download(appId, documentId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(d.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(d.fileName(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(d.content());
    }

    @PostMapping("/{id}/receive")
    public ApplicationDetail receive(@PathVariable String id) {
        return processing.receive(Params.uuid(id, "hồ sơ"));
    }

    @PostMapping("/auto-reject-mismatch")
    public AutoRejectApplicationsResponse autoRejectMismatch() {
        return processing.autoRejectMismatch();
    }

    @PostMapping("/{id}/decision")
    public ApplicationDetail decide(@PathVariable String id, @RequestBody(required = false) DecisionRequest body) {
        UUID appId = Params.uuid(id, "hồ sơ");
        String decision = body == null ? null : body.decision();
        String note = body == null ? null : body.note();
        Map<String, String> fields = new LinkedHashMap<>();
        if (!"APPROVE".equals(decision) && !"REJECT".equals(decision) && !"REQUEST_SUPPLEMENT".equals(decision)) {
            fields.put("decision", msg("MSG-E008", "quyết định"));
        }
        String trimmed = note == null ? "" : note.trim();
        if ("REJECT".equals(decision) && trimmed.isEmpty()) {
            fields.put("note", msg("MSG-E001", "Lý do từ chối"));
        } else if ("REQUEST_SUPPLEMENT".equals(decision) && trimmed.isEmpty()) {
            fields.put("note", msg("MSG-E001", "Nội dung yêu cầu bổ sung"));
        } else if (trimmed.length() > NOTE_MAX_LENGTH) {
            fields.put("note", msg("MSG-E007", "Ghi chú / lý do", String.valueOf(NOTE_MAX_LENGTH)));
        }
        return processing.decide(appId, decision, note, fields);
    }

    private String msg(String code, Object... args) {
        return messages.getMessage(code, args, ApiExceptionHandler.VI);
    }
}
