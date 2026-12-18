/* Cấu hình ánh xạ THU_TUC.ANH_XA_DIEN_SAN (DD-API-CIT-010 › QuyUocChung mục 1). */
package vn.tthc.citizen.service;

import java.util.List;
import tools.jackson.databind.JsonNode;

public record AnhXaDienSan(List<Subject> subjects) {

    public record Subject(String name, String label, String idKey, boolean self,
                          String source, String householdType, String arrayKey,
                          Cond prefillWhen, List<Field> fields) {}

    public record Field(String key, String label, String source, String householdType,
                        String column, String type, Boolean lock, String headKey, Cond when) {
        public boolean comparesOnly() {
            return "HEAD".equals(type)
                    || "RELATION".equals(type)
                    || "SAME_HOUSEHOLD".equals(type)
                    || "WITHIN_HEAD_TERM".equals(type)
                    || "CONSENT_ROLE".equals(type)
                    || "LICENSE_STATUS".equals(type)
                    || "HEALTH_CERT_VALID".equals(type);
        }

        public boolean isLocked() {
            return lock == null || lock;
        }
    }

    public record Cond(String key, String eq) {
        public static boolean holds(Cond c, JsonNode formData) {
            if (c == null) return true;
            JsonNode v = formData == null ? null : formData.get(c.key());
            return v != null && v.isValueNode() && v.asString().trim().equals(c.eq());
        }
    }

    public List<Subject> selfSubjects() {
        return subjects == null ? List.of()
                : subjects.stream().filter(s -> s.self() && (s.arrayKey() == null || s.arrayKey().isBlank())).toList();
    }
}
