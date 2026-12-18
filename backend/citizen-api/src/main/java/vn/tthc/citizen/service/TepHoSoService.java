/*
 * Tệp đính kèm của hồ sơ: tải lên, xóa, tải về (DD-API-CIT-004..006). Không tin tên tệp và Content-Type của trình
 * duyệt: loại tệp xác định bằng magic bytes, khóa S3 là UUID. Ghi S3 trước, CSDL lỗi thì xóa lại để không sinh tệp
 * mồ côi.
 */
package vn.tthc.citizen.service;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.citizen.domain.HoSo;
import vn.tthc.citizen.domain.TepHoSo;
import vn.tthc.citizen.repo.TepHoSoRepository;
import vn.tthc.citizen.security.CurrentUser;
import vn.tthc.citizen.web.ApiException;
import vn.tthc.citizen.web.HoSoDtos.DocumentInfo;

@Service
public class TepHoSoService {

    static final List<String> DEFAULT_TYPES = List.of("pdf", "jpg", "jpeg", "png");
    static final long DEFAULT_MAX_BYTES = 10L * 1024 * 1024;

    private static final Logger log = LoggerFactory.getLogger(TepHoSoService.class);

    private final HoSoService applicationService;
    private final TepHoSoRepository documents;
    private final LuuTruService storage;
    private final ObjectMapper mapper;

    public TepHoSoService(HoSoService applicationService, TepHoSoRepository documents,
                          LuuTruService storage, ObjectMapper mapper) {
        this.applicationService = applicationService;
        this.documents = documents;
        this.storage = storage;
        this.mapper = mapper;
    }

    enum Kind {
        PDF("pdf", "application/pdf"), JPEG("jpg", "image/jpeg"), PNG("png", "image/png");

        final String extension;
        final String contentType;

        Kind(String extension, String contentType) {
            this.extension = extension;
            this.contentType = contentType;
        }

        boolean matches(String ext) {
            return switch (this) {
                case PDF -> ext.equals("pdf");
                case JPEG -> ext.equals("jpg") || ext.equals("jpeg");
                case PNG -> ext.equals("png");
            };
        }
    }

    @Transactional(timeout = 30)
    public DocumentInfo upload(UUID applicationId, String docCode, String originalName, byte[] content) {
        HoSo app = applicationService.findMine(applicationId);
        HoSoService.requireDraft(app);

        String code = docCode == null ? "" : docCode.trim();
        if (code.isEmpty()) {
            throw ApiException.of(HttpStatus.BAD_REQUEST, "MSG-E008", "thành phần hồ sơ");
        }
        JsonNode rule = findRule(app, code);
        if (rule == null) {
            throw ApiException.of(HttpStatus.BAD_REQUEST, "MSG-E014");
        }

        if (content == null || content.length == 0) {
            throw ApiException.of(HttpStatus.BAD_REQUEST, "MSG-E008", "tệp");
        }

        List<String> allowed = allowedTypes(rule);
        String allowedText = String.join(", ", allowed).toUpperCase(Locale.ROOT);
        String name = cleanName(originalName);
        if (name.isEmpty()) {
            Kind guessed = sniff(content);
            name = guessed == null ? "" : "tep." + guessed.extension;
        }
        String ext = extension(name);
        if (!allowed.contains(ext)) {
            throw ApiException.of(HttpStatus.BAD_REQUEST, "MSG-E012", allowedText);
        }

        Kind kind = sniff(content);
        if (kind == null || !kind.matches(ext)) {
            throw ApiException.of(HttpStatus.BAD_REQUEST, "MSG-E012", allowedText);
        }

        long maxBytes = rule.hasNonNull("maxSizeKb") ? rule.get("maxSizeKb").asLong() * 1024 : DEFAULT_MAX_BYTES;
        if (content.length > maxBytes) {
            String limit = rule.hasNonNull("maxSizeKb") ? rule.get("maxSizeKb").asLong() + " KB" : "10 MB";
            throw ApiException.of(HttpStatus.BAD_REQUEST, "MSG-E013", limit);
        }

        UUID userId = CurrentUser.id();
        Instant now = Instant.now();
        TepHoSo doc = TepHoSo.create(app.getId(), code, name, kind.contentType,
                kind.extension, content.length, userId, now);
        storage.put(doc.getStorageKey(), content, kind.contentType);

        try {
            documents.saveAndFlush(doc);
        } catch (DataAccessException e) {
            deleteQuietly(doc);
            throw e;
        }

        app.touch(userId, now);
        log.info("document.uploaded applicationId={} documentId={} size={}", app.getId(), doc.getId(), content.length);
        return toInfo(doc);
    }

    @Transactional(timeout = 30)
    public void delete(UUID applicationId, UUID documentId) {
        HoSo app = applicationService.findMine(applicationId);
        HoSoService.requireDraft(app);
        TepHoSo doc = findDocument(app, documentId);

        documents.delete(doc);
        app.touch(CurrentUser.id(), Instant.now());
        deleteQuietly(doc);
        log.info("document.deleted applicationId={} documentId={}", app.getId(), doc.getId());
    }

    public record Download(TepHoSo document, byte[] content) {}

    @Transactional(readOnly = true, timeout = 30)
    public Download download(UUID applicationId, UUID documentId) {
        HoSo app = applicationService.findMine(applicationId);
        TepHoSo doc = findDocument(app, documentId);
        return new Download(doc, storage.get(doc.getStorageKey()));
    }

    public static DocumentInfo toInfo(TepHoSo d) {
        return new DocumentInfo(d.getId(), d.getDocCode(), d.getFileName(), d.getContentType(), d.getSizeBytes(),
                d.getUploadedAt());
    }

    private TepHoSo findDocument(HoSo app, UUID documentId) {
        if (documentId == null) {
            throw ApiException.of(HttpStatus.NOT_FOUND, "MSG-E010", "tệp đính kèm");
        }
        return documents.findByIdAndApplicationId(documentId, app.getId())
                .orElseThrow(() -> ApiException.of(HttpStatus.NOT_FOUND, "MSG-E010", "tệp đính kèm"));
    }

    private JsonNode findRule(HoSo app, String code) {
        for (JsonNode d : mapper.readTree(app.getProcedure().getRequiredDocuments())) {
            if (code.equals(d.path("code").asString())) {
                return d;
            }
        }
        return null;
    }

    private static List<String> allowedTypes(JsonNode rule) {
        if (rule.has("fileTypes") && rule.get("fileTypes").isArray()) {
            return rule.get("fileTypes").valueStream().map(n -> n.asString().toLowerCase(Locale.ROOT)).toList();
        }
        return DEFAULT_TYPES;
    }

    private void deleteQuietly(TepHoSo doc) {
        try {
            storage.delete(doc.getStorageKey());
        } catch (LuuTruException e) {
            log.warn("document.cleanup.failed documentId={}", doc.getId());
        }
    }

    static String cleanName(String original) {
        String n = original == null ? "" : original;
        n = n.substring(Math.max(n.lastIndexOf('/'), n.lastIndexOf('\\')) + 1).trim();
        if (n.length() > 255) {
            int dot = n.lastIndexOf('.');
            String ext = dot >= 0 && n.length() - dot <= 10 ? n.substring(dot) : "";
            n = n.substring(0, 255 - ext.length()) + ext;
        }
        return n;
    }

    static String extension(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    static Kind sniff(byte[] b) {
        if (startsWith(b, 0x25, 0x50, 0x44, 0x46, 0x2D)) {
            return Kind.PDF;
        }
        if (startsWith(b, 0xFF, 0xD8, 0xFF)) {
            return Kind.JPEG;
        }
        if (startsWith(b, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)) {
            return Kind.PNG;
        }
        return null;
    }

    private static boolean startsWith(byte[] b, int... prefix) {
        if (b.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if ((b[i] & 0xFF) != prefix[i]) {
                return false;
            }
        }
        return true;
    }
}
