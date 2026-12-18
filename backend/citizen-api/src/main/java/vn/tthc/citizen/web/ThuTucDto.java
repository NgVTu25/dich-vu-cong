/* Thông tin thủ tục trả về frontend; formSchema và requiredDocuments là JSON thật, không phải chuỗi. */
package vn.tthc.citizen.web;

import java.util.UUID;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.citizen.domain.ThuTuc;

public record ThuTucDto(UUID id, String code, String name, String field, String agency, int processingDays,
                        String fee, String legalBasis, String description, int version,
                        JsonNode requiredDocuments, JsonNode formSchema) {

    public static ThuTucDto summary(ThuTuc p, ObjectMapper mapper) {
        return new ThuTucDto(p.getId(), p.getCode(), p.getName(), p.getField(), p.getAgency(),
                p.getProcessingDays(), p.getFee(), p.getLegalBasis(), p.getDescription(), p.getVersion(),
                mapper.readTree(p.getRequiredDocuments()), null);
    }

    public static ThuTucDto full(ThuTuc p, ObjectMapper mapper) {
        return new ThuTucDto(p.getId(), p.getCode(), p.getName(), p.getField(), p.getAgency(),
                p.getProcessingDays(), p.getFee(), p.getLegalBasis(), p.getDescription(), p.getVersion(),
                mapper.readTree(p.getRequiredDocuments()), mapper.readTree(p.getFormSchema()));
    }
}
