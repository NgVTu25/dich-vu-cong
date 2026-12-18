/*
 * API hồ sơ của người dân (API-CIT-002..009), cần JWT vai trò CITIZEN. Controller chỉ đổi kiểu tham số; nghiệp vụ
 * nằm ở HoSoService và TepHoSoService.
 */
package vn.tthc.citizen.web;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.MessageSource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import vn.tthc.citizen.domain.HoSoStatus;
import vn.tthc.citizen.service.HoSoService;
import vn.tthc.citizen.service.TepHoSoService;
import vn.tthc.citizen.web.HoSoDtos.ApplicationDetail;
import vn.tthc.citizen.web.HoSoDtos.ApplicationSummary;
import vn.tthc.citizen.web.HoSoDtos.CreateRequest;
import vn.tthc.citizen.web.HoSoDtos.DocumentInfo;
import vn.tthc.citizen.web.HoSoDtos.PageResult;
import vn.tthc.citizen.web.HoSoDtos.UpdateRequest;

@RestController
@RequestMapping("/api/applications")
public class HoSoController {

    private final HoSoService applications;
    private final TepHoSoService documents;
    private final MessageSource messages;

    public HoSoController(HoSoService applications, TepHoSoService documents, MessageSource messages) {
        this.applications = applications;
        this.documents = documents;
        this.messages = messages;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApplicationDetail create(@RequestBody CreateRequest req) {
        return applications.create(req.procedureCode(), req.formData());
    }

    @PutMapping("/{id}")
    public ApplicationDetail update(@PathVariable String id, @RequestBody UpdateRequest req) {
        return applications.update(applicationId(id), req.formData());
    }

    @PostMapping(path = "/{id}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentInfo upload(@PathVariable String id,
                               @RequestParam(required = false) String docCode,
                               @RequestParam(required = false) MultipartFile file) {
        UUID appId = applicationId(id);
        try {
            byte[] content = file == null ? null : file.getBytes();
            String name = file == null ? null : file.getOriginalFilename();
            return documents.upload(appId, docCode, name, content);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @DeleteMapping("/{id}/documents/{docId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDocument(@PathVariable String id, @PathVariable String docId) {
        documents.delete(applicationId(id), uuidOrNull(docId));
    }

    @GetMapping("/{id}/documents/{docId}")
    public ResponseEntity<byte[]> download(@PathVariable String id, @PathVariable String docId) {
        TepHoSoService.Download d = documents.download(applicationId(id), uuidOrNull(docId));
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(d.document().getFileName(), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(d.document().getContentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(d.content());
    }

    @PostMapping("/{id}/submit")
    public ApplicationDetail submit(@PathVariable String id) {
        return applications.submit(applicationId(id));
    }

    @GetMapping
    public PageResult<ApplicationSummary> list(@RequestParam(required = false) String status,
                                               @RequestParam(required = false) String procedureCode,
                                               @RequestParam(required = false) String code,
                                               @RequestParam(required = false) String page,
                                               @RequestParam(required = false) String size) {
        Map<String, String> fields = new LinkedHashMap<>();
        HoSoStatus st = null;
        if (hasText(status)) {
            try {
                st = HoSoStatus.valueOf(status.trim());
            } catch (IllegalArgumentException e) {
                fields.put("status", msg("MSG-E002", "Trạng thái"));
            }
        }
        Integer p = hasText(page) ? intOrNull(page) : Integer.valueOf(0);
        if (p == null || p < 0) {
            fields.put("page", msg("MSG-E002", "Trang"));
        }
        Integer s = hasText(size) ? intOrNull(size) : Integer.valueOf(20);
        if (s == null || s < 1 || s > 100) {
            fields.put("size", msg("MSG-E002", "Số dòng mỗi trang"));
        }
        if (!fields.isEmpty()) {
            throw ApiException.invalidFields(fields);
        }
        return applications.listMine(st, hasText(procedureCode) ? procedureCode.trim() : null,
                hasText(code) ? code.trim() : null, p, s);
    }

    @GetMapping("/{id}")
    public ApplicationDetail get(@PathVariable String id) {
        return applications.getMine(applicationId(id));
    }

    private static UUID applicationId(String id) {
        UUID uuid = uuidOrNull(id);
        if (uuid == null) {
            throw ApiException.of(HttpStatus.NOT_FOUND, "MSG-E010", "hồ sơ");
        }
        return uuid;
    }

    private static UUID uuidOrNull(String s) {
        try {
            return UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static Integer intOrNull(String s) {
        try {
            return Integer.valueOf(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    private String msg(String code, Object... args) {
        return messages.getMessage(code, args, ApiExceptionHandler.VI);
    }
}
