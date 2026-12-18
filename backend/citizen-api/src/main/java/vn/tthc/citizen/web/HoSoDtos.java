/* Dữ liệu vào/ra của API hồ sơ API-CIT-002..009 (DD-API-CIT-002 › QuyUocChung). */
package vn.tthc.citizen.web;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
import vn.tthc.citizen.domain.HoSoStatus;

public final class HoSoDtos {

    private HoSoDtos() {
    }

    public record CreateRequest(String procedureCode, JsonNode formData) {}

    public record UpdateRequest(JsonNode formData) {}

    public record DocumentInfo(UUID id, String docCode, String fileName, String contentType, long sizeBytes,
                               Instant uploadedAt) {}

    public record EventInfo(String action, HoSoStatus fromStatus, HoSoStatus toStatus,
                            String actorName, String comment, Instant createdAt) {}

    public record ApplicationDetail(UUID id, String code, HoSoStatus status,
                                    String procedureCode, String procedureName, int processingDays, int formVersion,
                                    JsonNode formSchema, JsonNode requiredDocuments, JsonNode formData,
                                    String officerNote,
                                    Instant submittedAt, LocalDate dueDate, Instant createdAt, Instant updatedAt,
                                    List<DocumentInfo> documents, List<EventInfo> events) {}

    public record ApplicationSummary(UUID id, String code, String procedureCode, String procedureName,
                                     HoSoStatus status, Instant submittedAt, LocalDate dueDate,
                                     Instant createdAt, Instant updatedAt) {}

    public record PageResult<T>(List<T> items, int page, int size, long totalItems, int totalPages) {}
}
