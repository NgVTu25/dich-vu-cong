/* Kết quả đối chiếu với dữ liệu dân cư (API-OFF-003; bảng đối chiếu của API-OFF-006 dùng cùng Item, Summary). */
package vn.tthc.officer.web;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class DoiChieuDtos {

    private DoiChieuDtos() {
    }

    public record Summary(int match, int mismatch, int empty, int notFound) {
        public static Summary of(List<Item> items) {
            int m = 0, x = 0, e = 0, n = 0;
            for (Item i : items) {
                switch (i.result()) {
                    case "MATCH" -> m++;
                    case "MISMATCH" -> x++;
                    case "EMPTY" -> e++;
                    default -> n++;
                }
            }
            return new Summary(m, x, e, n);
        }
    }

    public record Subject(String name, String label, String citizenId, boolean found) {}

    public record Item(String subject, String key, String label, String type, String submitted, String registry,
                       String result) {}

    public record VerificationResult(UUID applicationId, Instant checkedAt, boolean applicable, Summary summary,
                                     List<Subject> subjects, List<Item> items,
                                     boolean basicInfoMatched, List<String> basicInfoMismatches) {}
}
