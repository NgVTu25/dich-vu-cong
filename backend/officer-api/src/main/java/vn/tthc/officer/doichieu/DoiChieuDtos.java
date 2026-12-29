/** DTO kết quả đối chiếu với dữ liệu dân cư (TongHopDoiChieu, MucDoiChieu). */
package vn.tthc.officer.doichieu;

import java.util.List;

public final class DoiChieuDtos {

    private DoiChieuDtos() {}

    public record TongHopDoiChieu(int khop, int lech, int rong, int khongCoDuLieu) {
        public static TongHopDoiChieu tao(List<MucDoiChieu> danhSach) {
            int khop = 0, lech = 0, rong = 0, khongCoDuLieu = 0;
            for (MucDoiChieu muc : danhSach) {
                switch (muc.ketQua()) {
                    case "MATCH" -> khop++;
                    case "MISMATCH" -> lech++;
                    case "EMPTY" -> rong++;
                    default -> khongCoDuLieu++;
                }
            }
            return new TongHopDoiChieu(khop, lech, rong, khongCoDuLieu);
        }
    }

    public record MucDoiChieu(String doiTuong, String khoa, String nhan, String kieu, String giaTriKhai, String giaTriDanCu,
                              String ketQua) {}
}
