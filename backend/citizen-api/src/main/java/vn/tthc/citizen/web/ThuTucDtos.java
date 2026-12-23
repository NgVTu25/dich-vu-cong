/* Dữ liệu trả về của API-CIT-014, API-CIT-015. Tên thuộc tính là tên trường JSON trong BD. */
package vn.tthc.citizen.web;

import com.fasterxml.jackson.annotation.JsonRawValue;
import vn.tthc.citizen.domain.ThuTuc;

public final class ThuTucDtos {

    private ThuTucDtos() {
    }

    // @JsonRawValue: cột JSONB đã là JSON, không có nó sẽ ra chuỗi JSON bị escape.
    public record ProcedureRow(String code, String nationalCode, String name, String field, String agency,
                               int processingDays, String fee, @JsonRawValue String requiredDocuments) {}

    public record ProcedureDetail(String code, String nationalCode, String name, String field, String agency,
                                  int processingDays, String fee, @JsonRawValue String requiredDocuments,
                                  String legalBasis, String description, @JsonRawValue String formSchema) {

        public static ProcedureDetail tuThuTuc(ThuTuc thuTuc) {
            return new ProcedureDetail(thuTuc.getMaThuTuc(), thuTuc.getMaQuocGia(), thuTuc.getTenThuTuc(),
                    thuTuc.getLinhVuc(), thuTuc.getCoQuanGiaiQuyet(), thuTuc.getSoNgayXuLy(), thuTuc.getLePhi(),
                    thuTuc.getGiayToYeuCau(), thuTuc.getCanCuPhapLy(), thuTuc.getMoTa(), thuTuc.getBieuMauJson());
        }
    }
}
