/** DTO kết quả đối chiếu với dữ liệu dân cư (Summary, Item). */
package vn.tthc.officer.web;

import java.util.List;

public final class DoiChieuDtos {

    private DoiChieuDtos() {}

    public record Summary(int match, int mismatch, int empty, int notFound) {
        public static Summary tao(List<Item> danhSach) {
            int khop = 0, lech = 0, rong = 0, khongTimThay = 0;
            for (Item muc : danhSach) {
                switch (muc.result()) {
                    case "MATCH" -> khop++;
                    case "MISMATCH" -> lech++;
                    case "EMPTY" -> rong++;
                    default -> khongTimThay++;
                }
            }
            return new Summary(khop, lech, rong, khongTimThay);
        }
    }

    public record Item(String subject, String key, String label, String type, String submitted, String registry,
                       String result) {}
}
