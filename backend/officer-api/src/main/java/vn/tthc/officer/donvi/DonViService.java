/** Đọc, ghi DON_VI và DIA_BAN_DON_VI (DD_API-OFF-023_024, PR-4 mục 6). */
package vn.tthc.officer.donvi;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.context.MessageSource;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.tthc.officer.common.ApiException;
import vn.tthc.officer.common.CurrentUser;
import vn.tthc.officer.common.KetQuaTrang;
import vn.tthc.officer.common.Params;
import vn.tthc.officer.donvi.DonViController.YeuCauDonVi;
import vn.tthc.officer.nhatky.DongNhatKy;
import vn.tthc.officer.nhatky.NhatKyThaoTacService;
import vn.tthc.officer.nhatky.ThaoTac;

@Service
public class DonViService {

    private static final ZoneId GIO_VN = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Pattern DINH_DANG_MA = Pattern.compile("[A-Z0-9_-]{2,30}");
    private static final int SO_DIA_BAN_TOI_DA = 1000;

    private final NamedParameterJdbcTemplate jdbc;
    private final NhatKyThaoTacService nhatKy;
    private final MessageSource messages;
    private final Clock dongHo;

    public DonViService(NamedParameterJdbcTemplate jdbc, NhatKyThaoTacService nhatKy, MessageSource messages,
                        Clock dongHo) {
        this.jdbc = jdbc;
        this.nhatKy = nhatKy;
        this.messages = messages;
        this.dongHo = dongHo;
    }

    public record DiaBan(String maThuTuc, Integer maTinh, Integer maXa) {}

    public record DonVi(UUID id, String maDonVi, String tenDonVi, String loaiDonVi, int maTinh, Integer maXa,
                        boolean dangHoatDong, List<DiaBan> diaBan) {}

    private record DiaBanDangHieuLuc(UUID id, DiaBan diaBan, LocalDate ngayHieuLuc) {}

    @Transactional(readOnly = true, timeout = 5)
    public KetQuaTrang<DonVi> layDanhSach(String tuKhoa, int trang, int kichThuoc) {
        // position để % và _ không là ký tự đại diện.
        String dieuKien = tuKhoa.isEmpty() ? ""
                : " WHERE position(lower(:tuKhoa) IN lower(concat_ws(' ', MA_DON_VI, TEN_DON_VI))) > 0";
        Map<String, Object> thamSo = Map.of("tuKhoa", tuKhoa, "kichThuoc", kichThuoc,
                "viTriBatDau", (long) trang * kichThuoc);
        List<DonVi> danhSach = jdbc.query("""
                SELECT ID, MA_DON_VI, TEN_DON_VI, LOAI_DON_VI, MA_TINH, MA_XA, DANG_HOAT_DONG
                  FROM DON_VI%s
                 ORDER BY MA_DON_VI
                 LIMIT :kichThuoc OFFSET :viTriBatDau""".formatted(dieuKien), thamSo, (rs, i) -> new DonVi(
                rs.getObject("id", UUID.class), rs.getString("ma_don_vi"), rs.getString("ten_don_vi"),
                rs.getString("loai_don_vi"), rs.getInt("ma_tinh"), rs.getObject("ma_xa", Integer.class),
                rs.getBoolean("dang_hoat_dong"), new ArrayList<>()));
        if (!danhSach.isEmpty()) {
            Map<UUID, DonVi> theoId = danhSach.stream().collect(Collectors.toMap(DonVi::id, d -> d));
            jdbc.query("""
                    SELECT ID_DON_VI, MA_THU_TUC, MA_TINH, MA_XA
                      FROM DIA_BAN_DON_VI
                     WHERE ID_DON_VI IN (:ids) AND NGAY_HET_HIEU_LUC IS NULL
                     ORDER BY MA_THU_TUC, MA_TINH, MA_XA""", Map.of("ids", theoId.keySet()), rs -> {
                theoId.get(rs.getObject("id_don_vi", UUID.class)).diaBan().add(new DiaBan(
                        rs.getString("ma_thu_tuc"), rs.getInt("ma_tinh"), rs.getObject("ma_xa", Integer.class)));
            });
        }
        Long tongSo = jdbc.queryForObject("SELECT count(*) FROM DON_VI" + dieuKien, thamSo, Long.class);
        return KetQuaTrang.tao(danhSach, trang, kichThuoc, tongSo == null ? 0 : tongSo);
    }

    @Transactional(timeout = 5)
    public UUID tao(YeuCauDonVi yeuCau) {
        Map<String, String> loiTruong = new LinkedHashMap<>();
        String maDonVi = yeuCau.maDonVi() == null ? "" : yeuCau.maDonVi().strip();
        if (maDonVi.isEmpty()) {
            themLoi(loiTruong, "maDonVi", "MSG-E001", "Mã đơn vị");
        } else if (!DINH_DANG_MA.matcher(maDonVi).matches()) {
            themLoi(loiTruong, "maDonVi", "MSG-E002", "Mã đơn vị");
        }
        LoaiDonVi loai = null;
        for (LoaiDonVi giaTri : LoaiDonVi.values()) {
            if (giaTri.name().equals(yeuCau.loaiDonVi())) loai = giaTri;
        }
        if (loai == null) {
            themLoi(loiTruong, "loaiDonVi", yeuCau.loaiDonVi() == null ? "MSG-E001" : "MSG-E002", "Loại đơn vị");
        }
        String tenDonVi = kiemTraThongTin(yeuCau, loai, loiTruong);
        if (!loiTruong.isEmpty()) {
            throw ApiException.duLieuKhongHopLe(loiTruong);
        }
        UUID id = UUID.randomUUID();
        try {
            jdbc.update("""
                    INSERT INTO DON_VI (ID, MA_DON_VI, TEN_DON_VI, LOAI_DON_VI, MA_TINH, MA_XA, DANG_HOAT_DONG,
                                        NGUOI_TAO, NGUOI_SUA)
                    VALUES (:id, :maDonVi, :tenDonVi, :loaiDonVi, :maTinh, :maXa, TRUE, :maQuanTri, :maQuanTri)""",
                    new MapSqlParameterSource("id", id)
                            .addValue("maDonVi", maDonVi)
                            .addValue("tenDonVi", tenDonVi)
                            .addValue("loaiDonVi", loai.name())
                            .addValue("maTinh", yeuCau.maTinh())
                            .addValue("maXa", yeuCau.maXa())
                            .addValue("maQuanTri", CurrentUser.layMaNguoiDung()));
        } catch (DuplicateKeyException e) {
            throw trung();
        }
        ghiNhatKy(ThaoTac.UNIT_CREATE, id);
        return id;
    }

    @Transactional(timeout = 5)
    public void sua(UUID id, YeuCauDonVi yeuCau) {
        LoaiDonVi loai = khoaDonVi(id);
        Map<String, String> loiTruong = new LinkedHashMap<>();
        String tenDonVi = kiemTraThongTin(yeuCau, loai, loiTruong);
        if (yeuCau.dangHoatDong() == null) {
            themLoi(loiTruong, "dangHoatDong", "MSG-E001", "Trạng thái hoạt động");
        }
        if (!loiTruong.isEmpty()) {
            throw ApiException.duLieuKhongHopLe(loiTruong);
        }
        jdbc.update("""
                UPDATE DON_VI
                   SET TEN_DON_VI = :tenDonVi, MA_TINH = :maTinh, MA_XA = :maXa, DANG_HOAT_DONG = :dangHoatDong,
                       NGAY_SUA = now(), NGUOI_SUA = :maQuanTri
                 WHERE ID = :id""", new MapSqlParameterSource("id", id)
                .addValue("tenDonVi", tenDonVi)
                .addValue("maTinh", yeuCau.maTinh())
                .addValue("maXa", yeuCau.maXa())
                .addValue("dangHoatDong", yeuCau.dangHoatDong())
                .addValue("maQuanTri", CurrentUser.layMaNguoiDung()));
        ghiNhatKy(ThaoTac.UNIT_UPDATE, id);
    }

    /** PR-4 mục 6: chỉ đóng dòng bị bỏ và thêm dòng mới. */
    @Transactional(timeout = 5)
    public void luuDiaBan(UUID id, List<DiaBan> diaBan) {
        LoaiDonVi loai = khoaDonVi(id);
        kiemTraDiaBan(loai, diaBan);
        LocalDate homNay = LocalDate.ofInstant(dongHo.instant(), GIO_VN);
        UUID maQuanTri = CurrentUser.layMaNguoiDung();

        List<DiaBanDangHieuLuc> hienTai = jdbc.query("""
                SELECT ID, MA_THU_TUC, MA_TINH, MA_XA, NGAY_HIEU_LUC
                  FROM DIA_BAN_DON_VI
                 WHERE ID_DON_VI = :id AND NGAY_HET_HIEU_LUC IS NULL""", Map.of("id", id),
                (rs, i) -> new DiaBanDangHieuLuc(rs.getObject("id", UUID.class),
                        new DiaBan(rs.getString("ma_thu_tuc"), rs.getInt("ma_tinh"), rs.getObject("ma_xa", Integer.class)),
                        rs.getObject("ngay_hieu_luc", LocalDate.class)));
        Set<DiaBan> moi = new HashSet<>(diaBan);

        for (DiaBanDangHieuLuc dong : hienTai) {
            if (moi.remove(dong.diaBan())) continue;
            if (dong.ngayHieuLuc().isBefore(homNay)) {
                jdbc.update("""
                        UPDATE DIA_BAN_DON_VI
                           SET NGAY_HET_HIEU_LUC = :ngay, NGAY_SUA = now(), NGUOI_SUA = :maQuanTri
                         WHERE ID = :idDong""",
                        Map.of("ngay", homNay.minusDays(1), "maQuanTri", maQuanTri, "idDong", dong.id()));
            } else {
                jdbc.update("DELETE FROM DIA_BAN_DON_VI WHERE ID = :idDong", Map.of("idDong", dong.id()));
            }
        }
        // Thứ tự cố định giảm khóa chéo; hai đơn vị hoán đổi địa bàn vẫn có thể deadlock, khi đó trả 409.
        SqlParameterSource[] dongMoi = moi.stream()
                .sorted(Comparator.comparing(DiaBan::maThuTuc).thenComparing(DiaBan::maTinh)
                        .thenComparing(d -> d.maXa() == null ? 0 : d.maXa()))
                .map(d -> new MapSqlParameterSource("id", UUID.randomUUID())
                        .addValue("idDonVi", id)
                        .addValue("maThuTuc", d.maThuTuc())
                        .addValue("maTinh", d.maTinh())
                        .addValue("maXa", d.maXa())
                        .addValue("ngay", homNay)
                        .addValue("maQuanTri", maQuanTri))
                .toArray(SqlParameterSource[]::new);
        try {
            if (dongMoi.length > 0) {
                jdbc.batchUpdate("""
                        INSERT INTO DIA_BAN_DON_VI (ID, ID_DON_VI, MA_THU_TUC, MA_TINH, MA_XA, NGAY_HIEU_LUC,
                                                    NGUOI_TAO, NGUOI_SUA)
                        VALUES (:id, :idDonVi, :maThuTuc, :maTinh, :maXa, :ngay, :maQuanTri, :maQuanTri)""", dongMoi);
            }
        } catch (DuplicateKeyException | PessimisticLockingFailureException e) {
            throw trung();
        }
        ghiNhatKy(ThaoTac.UNIT_AREA_UPDATE, id);
    }

    private LoaiDonVi khoaDonVi(UUID id) {
        List<String> loai = jdbc.queryForList("SELECT LOAI_DON_VI FROM DON_VI WHERE ID = :id FOR UPDATE",
                Map.of("id", id), String.class);
        if (loai.isEmpty()) {
            throw ApiException.tao(HttpStatus.NOT_FOUND, "MSG-E010", "đơn vị");
        }
        return LoaiDonVi.valueOf(loai.getFirst());
    }

    /** Kiểm tra các trường sửa được; trả về tên đã bỏ khoảng trắng. {@code loai} null thì bỏ qua mã xã. */
    private String kiemTraThongTin(YeuCauDonVi yeuCau, LoaiDonVi loai, Map<String, String> loiTruong) {
        String tenDonVi = yeuCau.tenDonVi() == null ? "" : yeuCau.tenDonVi().strip();
        if (tenDonVi.isEmpty()) {
            themLoi(loiTruong, "tenDonVi", "MSG-E001", "Tên đơn vị");
        } else if (tenDonVi.length() > 255) {
            themLoi(loiTruong, "tenDonVi", "MSG-E007", "Tên đơn vị", 255);
        }
        kiemTraSoDuong(yeuCau.maTinh(), "maTinh", "Mã tỉnh", loiTruong);
        if (loai == LoaiDonVi.CONG_AN_XA) {
            kiemTraSoDuong(yeuCau.maXa(), "maXa", "Mã xã", loiTruong);
        } else if (loai == LoaiDonVi.PHONG_CSGT && yeuCau.maXa() != null) {
            themLoi(loiTruong, "maXa", "MSG-E002", "Mã xã");
        }
        return tenDonVi;
    }

    private void kiemTraDiaBan(LoaiDonVi loai, List<DiaBan> diaBan) {
        Map<String, String> loiTruong = new LinkedHashMap<>();
        if (diaBan == null) {
            themLoi(loiTruong, "diaBan", "MSG-E001", "Địa bàn");
        } else if (diaBan.size() > SO_DIA_BAN_TOI_DA) {
            themLoi(loiTruong, "diaBan", "MSG-E002", "Địa bàn");
        } else {
            Set<DiaBan> daCo = new HashSet<>();
            for (int i = 0; i < diaBan.size(); i++) {
                DiaBan dong = diaBan.get(i);
                String o = "diaBan[" + i + "].";
                if (dong == null || dong.maThuTuc() == null || !loai.layMaThuTuc().contains(dong.maThuTuc())
                        || !daCo.add(dong)) {
                    themLoi(loiTruong, o + "maThuTuc", "MSG-E002", "Thủ tục");
                    continue;
                }
                kiemTraSoDuong(dong.maTinh(), o + "maTinh", "Mã tỉnh", loiTruong);
                if (loai == LoaiDonVi.CONG_AN_XA) {
                    kiemTraSoDuong(dong.maXa(), o + "maXa", "Mã xã", loiTruong);
                } else if (dong.maXa() != null) {
                    themLoi(loiTruong, o + "maXa", "MSG-E002", "Mã xã");
                }
            }
        }
        if (!loiTruong.isEmpty()) {
            throw ApiException.duLieuKhongHopLe(loiTruong);
        }
    }

    private void kiemTraSoDuong(Integer giaTri, String o, String nhan, Map<String, String> loiTruong) {
        if (giaTri == null) {
            themLoi(loiTruong, o, "MSG-E001", nhan);
        } else if (giaTri <= 0) {
            themLoi(loiTruong, o, "MSG-E002", nhan);
        }
    }

    private void themLoi(Map<String, String> loiTruong, String o, String ma, Object... thamSo) {
        loiTruong.put(o, messages.getMessage(ma, thamSo, Params.VI));
    }

    private void ghiNhatKy(ThaoTac thaoTac, UUID id) {
        nhatKy.ghiNgay(List.of(DongNhatKy.veDonVi(thaoTac, CurrentUser.layMaNguoiDung(), id)));
    }

    private static ApiException trung() {
        return ApiException.tao(HttpStatus.CONFLICT, "MSG-E040");
    }
}
