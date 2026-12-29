/** Kết quả phân trang chung cho các API danh sách. */
package vn.tthc.officer.common;

import java.util.List;

public record KetQuaTrang<T>(List<T> danhSach, int trang, int kichThuoc, long tongSo, int tongSoTrang) {

    public static <T> KetQuaTrang<T> tao(List<T> danhSach, int trang, int kichThuoc, long tongSo) {
        return new KetQuaTrang<>(danhSach, trang, kichThuoc, tongSo, (int) ((tongSo + kichThuoc - 1) / kichThuoc));
    }
}
