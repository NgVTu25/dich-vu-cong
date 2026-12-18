/* TBL-008 – Thủ tục hành chính; formSchema và requiredDocuments là chuỗi JSON. */
package vn.tthc.officer.domain;

import java.util.UUID;

public record ThuTuc(UUID id, String code, String name, String field, String agency, int processingDays,
                     String fee, String legalBasis, String description, int version,
                     String requiredDocuments, String formSchema) {}
