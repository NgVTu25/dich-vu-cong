/* DTO hồ sơ phía cán bộ (API-OFF-001, 002), cùng tên trường với citizen-api. */
package vn.tthc.officer.web;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import tools.jackson.databind.JsonNode;

public final class HoSoDtos {

    private HoSoDtos() {
    }

    public record ApplicationRow(UUID id, String code, String procedureCode, String procedureName, String applicantName,
                                 String applicantCitizenId, Instant submittedAt, LocalDate dueDate, String status,
                                 String assigneeName) {}

    public record DocumentInfo(UUID id, String docCode, String fileName, String contentType, long sizeBytes,
                               Instant uploadedAt) {}

    public record EventInfo(String action, String fromStatus, String toStatus, String actorName, String comment,
                            Instant createdAt) {}

    public record ApplicationDetail(UUID id, String code, String status, String procedureCode, String procedureName,
                                    int processingDays, int formVersion, JsonNode formSchema, JsonNode requiredDocuments,
                                    JsonNode formData, Instant submittedAt, LocalDate dueDate, Instant createdAt,
                                    Instant updatedAt, String applicantName, String applicantCitizenId,
                                    UUID assigneeId, String assigneeName, String officerNote,
                                    List<DocumentInfo> documents, List<EventInfo> events) {}

    public record DecisionRequest(String decision, String note) {}

    public record AutoRejectApplicationsResponse(int checkedCount, int rejectedCount, List<String> rejectedCodes) {}

    public record Download(String fileName, String contentType, byte[] content) {}
}
