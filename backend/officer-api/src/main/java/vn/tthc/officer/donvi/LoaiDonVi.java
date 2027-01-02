/** DON_VI.LOAI_DON_VI và các thủ tục mà loại đơn vị đó thụ lý. */
package vn.tthc.officer.donvi;

import java.util.List;

public enum LoaiDonVi {
    CONG_AN_XA(List.of("TAM_TRU", "THUONG_TRU", "TAM_VANG")),
    PHONG_CSGT(List.of("GPLX"));

    private final List<String> maThuTuc;

    LoaiDonVi(List<String> maThuTuc) { this.maThuTuc = maThuTuc; }

    public List<String> layMaThuTuc() { return maThuTuc; }
}
