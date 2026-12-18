/* Thông tin thủ tục trả về frontend; formSchema và requiredDocuments là JSON thật, không phải chuỗi. */
package vn.tthc.officer.web;

import java.util.UUID;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.officer.domain.ThuTuc;

public record ThuTucDto(UUID id, String code, String name, String field, String agency, int processingDays,
                        String fee, String legalBasis, String description, int version,
                        JsonNode requiredDocuments, JsonNode formSchema) {

    public static ThuTucDto summary(ThuTuc p, ObjectMapper mapper) {
        return new ThuTucDto(p.id(), p.code(), p.name(), p.field(), p.agency(),
                p.processingDays(), p.fee(), p.legalBasis(), p.description(), p.version(),
                mapper.readTree(p.requiredDocuments()), null);
    }

    public static ThuTucDto full(ThuTuc p, ObjectMapper mapper) {
        return new ThuTucDto(p.id(), p.code(), p.name(), p.field(), p.agency(),
                p.processingDays(), p.fee(), p.legalBasis(), p.description(), p.version(),
                mapper.readTree(p.requiredDocuments()), mapper.readTree(p.formSchema()));
    }
}
