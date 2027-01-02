/** Ghi CAN_BO_LINH_VUC: mỗi cán bộ thuộc tối đa một đơn vị (API-OFF-024, PR-4 mục 6). */
package vn.tthc.officer.donvi;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.tthc.officer.common.ApiException;
import vn.tthc.officer.common.CurrentUser;
import vn.tthc.officer.common.Params;
import vn.tthc.officer.nhatky.DongNhatKy;
import vn.tthc.officer.nhatky.NhatKyThaoTacService;
import vn.tthc.officer.nhatky.ThaoTac;

@Service
public class PhanCongService {

    private final NamedParameterJdbcTemplate jdbc;
    private final NhatKyThaoTacService nhatKy;
    private final MessageSource messages;

    public PhanCongService(NamedParameterJdbcTemplate jdbc, NhatKyThaoTacService nhatKy, MessageSource messages) {
        this.jdbc = jdbc;
        this.nhatKy = nhatKy;
        this.messages = messages;
    }

    /** {@code linhVuc} rỗng là gỡ phân công, khi đó không cần đơn vị. */
    @Transactional(timeout = 5)
    public void phanCong(UUID idCanBo, String idDonViTho, List<String> linhVucTho) {
        if (linhVucTho == null) {
            throw loi("linhVuc", "MSG-E001", "Lĩnh vực");
        }
        if (jdbc.queryForList("SELECT ID FROM NGUOI_DUNG WHERE ID = :id AND VAI_TRO = 'OFFICER' FOR UPDATE",
                Map.of("id", idCanBo), UUID.class).isEmpty()) {
            throw ApiException.tao(HttpStatus.NOT_FOUND, "MSG-E010", "tài khoản");
        }
        List<String> linhVuc = linhVucTho.stream().distinct().toList();
        UUID idDonVi = linhVuc.isEmpty() ? null : kiemTraDonVi(idDonViTho, linhVuc);

        jdbc.update("DELETE FROM CAN_BO_LINH_VUC WHERE ID_CAN_BO = :id", Map.of("id", idCanBo));
        UUID maQuanTri = CurrentUser.layMaNguoiDung();
        for (String giaTri : linhVuc) {
            jdbc.update("""
                    INSERT INTO CAN_BO_LINH_VUC (ID_CAN_BO, ID_DON_VI, LINH_VUC, NGUOI_TAO, NGUOI_SUA)
                    VALUES (:idCanBo, :idDonVi, :linhVuc, :maQuanTri, :maQuanTri)""",
                    new MapSqlParameterSource("idCanBo", idCanBo)
                            .addValue("idDonVi", idDonVi)
                            .addValue("linhVuc", giaTri)
                            .addValue("maQuanTri", maQuanTri));
        }
        nhatKy.ghiNgay(List.of(DongNhatKy.veTaiKhoan(ThaoTac.OFFICER_ASSIGN, maQuanTri, idCanBo, null)));
    }

    /** Khóa đơn vị (FOR SHARE) để không bị ngưng giữa chừng, và kiểm tra lĩnh vực đúng loại đơn vị. */
    private UUID kiemTraDonVi(String idDonViTho, List<String> linhVuc) {
        if (idDonViTho == null || idDonViTho.isBlank()) {
            throw loi("idDonVi", "MSG-E001", "Đơn vị");
        }
        UUID idDonVi = Params.layThamSoUuid(idDonViTho, "đơn vị");
        List<String> loai = jdbc.queryForList(
                "SELECT LOAI_DON_VI FROM DON_VI WHERE ID = :id AND DANG_HOAT_DONG FOR SHARE",
                Map.of("id", idDonVi), String.class);
        if (loai.isEmpty()) {
            throw ApiException.tao(HttpStatus.NOT_FOUND, "MSG-E010", "đơn vị");
        }
        List<String> hopLe = jdbc.queryForList("SELECT DISTINCT LINH_VUC FROM THU_TUC WHERE MA_THU_TUC IN (:ma)",
                Map.of("ma", LoaiDonVi.valueOf(loai.getFirst()).layMaThuTuc()), String.class);
        if (!hopLe.containsAll(linhVuc)) {
            throw loi("linhVuc", "MSG-E002", "Lĩnh vực");
        }
        return idDonVi;
    }

    private ApiException loi(String o, String ma, String nhan) {
        Map<String, String> loiTruong = new LinkedHashMap<>();
        loiTruong.put(o, messages.getMessage(ma, new Object[] {nhan}, Params.VI));
        return ApiException.duLieuKhongHopLe(loiTruong);
    }
}
