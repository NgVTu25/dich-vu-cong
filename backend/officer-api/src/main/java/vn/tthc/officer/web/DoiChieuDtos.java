/** DTO kết quả đối chiếu với dữ liệu dân cư (Summary, Item). */
package vn.tthc.officer.web;

import java.util.List;

public final class DoiChieuDtos {

    private DoiChieuDtos() {}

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

    public record Item(String subject, String key, String label, String type, String submitted, String registry,
                       String result) {}
}
