/** Kết quả phân trang chung cho các API danh sách. */
package vn.tthc.officer.web;

import java.util.List;

public record PageResult<T>(List<T> items, int page, int size, long totalItems, int totalPages) {

    public static <T> PageResult<T> tao(List<T> items, int page, int size, long tongSo) {
        return new PageResult<>(items, page, size, tongSo, (int) ((tongSo + size - 1) / size));
    }
}
