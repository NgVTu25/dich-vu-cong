/** Kiểm thử lược đồ hồ sơ và 4 biểu mẫu do migration V5, V6, V9, V25, V31 tạo (TBL-002, TBL-008) trên PostgreSQL thật. */
package vn.tthc.citizen.hoso;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import vn.tthc.citizen.test.PostgresTestcontainer;

@SpringBootTest
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class HoSoMigrationIT {

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private DataSource dataSource;

    private UUID themHoSo(String trangThai) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO HO_SO (ID, ID_THU_TUC, ID_NGUOI_NOP, TRANG_THAI, PHIEN_BAN_BIEU_MAU, NGUOI_TAO, NGUOI_SUA)
                SELECT ?, t.ID, n.ID, ?, t.PHIEN_BAN, n.ID, n.ID
                  FROM THU_TUC t, NGUOI_DUNG n
                 WHERE t.MA_THU_TUC = 'TAM_VANG' AND n.SO_CCCD = '001090000001'
                """, id, trangThai);
        return id;
    }

    private UUID themDonVi(String maDonVi, String loaiDonVi, int maTinh, Integer maXa) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO DON_VI (ID, MA_DON_VI, TEN_DON_VI, LOAI_DON_VI, MA_TINH, MA_XA, NGUOI_TAO, NGUOI_SUA)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)""",
                id, maDonVi, "Đơn vị kiểm thử " + maDonVi, loaiDonVi, maTinh, maXa, id, id);
        return id;
    }

    private void xoaDonViVaDiaBan(UUID... danhSachIdDonVi) {
        for (UUID idDonVi : danhSachIdDonVi) {
            jdbc.update("DELETE FROM DIA_BAN_DON_VI WHERE ID_DON_VI = ?", idDonVi);
            jdbc.update("DELETE FROM DON_VI WHERE ID = ?", idDonVi);
        }
    }

    @Test
    void dangApDungDung4ThuTuc() {
        assertThat(jdbc.queryForList("SELECT MA_THU_TUC FROM THU_TUC WHERE DANG_AP_DUNG ORDER BY MA_THU_TUC", String.class))
                .containsExactly("GPLX", "TAM_TRU", "TAM_VANG", "THUONG_TRU");
    }

    /** Thiếu initEmpty thì người đăng ký tạm trú một mình không nộp được (DD-SCR-CIT-003 QA-04). */
    @Test
    void bieuMauTamTru_haiBangDuocDeTrong() {
        assertThat(jdbc.queryForList("""
                SELECT bang ->> 'key'
                  FROM THU_TUC, jsonb_path_query(BIEU_MAU_JSON, 'strict $.** ? (@.type == "datagrid" && @.initEmpty == true)') AS bang
                 WHERE MA_THU_TUC = 'TAM_TRU'
                """, String.class)).containsExactlyInAnyOrder("thanhVienCungThayDoi", "danhSachXinYKien");
    }

    @Test
    void bieuMauThuongTru_bonBangDuocDeTrong() {
        assertThat(jdbc.queryForList("""
                SELECT bang ->> 'key'
                  FROM THU_TUC, jsonb_path_query(BIEU_MAU_JSON, 'strict $.** ? (@.type == "datagrid" && @.initEmpty == true)') AS bang
                 WHERE MA_THU_TUC = 'THUONG_TRU'
                """, String.class)).containsExactlyInAnyOrder(
                "quaTrinhSongLamViec", "nguoiThanRuotThit", "thanhVienCungThayDoi", "danhSachXinYKien");
    }

    @Test
    void hoSo_choPhepNhapChuaCoMaVaChoBoSung() {
        assertThatCode(() -> {
            themHoSo("DRAFT");
            themHoSo("NEED_SUPPLEMENT");
        }).doesNotThrowAnyException();
    }

    /** T2: Đọc cấu hình quy trình của 4 thủ tục sau migration V30. */
    @Test
    void thuTuc_cauHinhQuyTrinhDung4ThuTuc() {
        List<Map<String, Object>> danhSach = jdbc.queryForList("""
                SELECT MA_THU_TUC, MA_QUOC_GIA, CHO_LUU_NHAP, CHO_SUA_CUNG_MA, CHO_TAM_DUNG_HAN,
                       LOAI_PHIEU_HEN, SO_NGAY_XU_LY, SO_NGAY_PHUC_TAP, SO_NGAY_BAN_IN, LE_PHI
                  FROM THU_TUC
                 ORDER BY MA_THU_TUC""");

        assertThat(danhSach).hasSize(4);
        assertThat(danhSach.get(0)).containsEntry("ma_thu_tuc", "GPLX")
                .containsEntry("ma_quoc_gia", "1.115978")
                .containsEntry("cho_luu_nhap", true)
                .containsEntry("cho_sua_cung_ma", true)
                .containsEntry("cho_tam_dung_han", false)
                .containsEntry("loai_phieu_hen", "PHIEU_HEN_GPLX")
                .containsEntry("so_ngay_xu_ly", 1)
                .containsEntry("so_ngay_phuc_tap", null)
                .containsEntry("so_ngay_ban_in", new BigDecimal("2.5"))
                .containsEntry("le_phi", "115.000đ");
        assertThat(danhSach.get(1)).containsEntry("ma_thu_tuc", "TAM_TRU")
                .containsEntry("ma_quoc_gia", "1.116789")
                .containsEntry("cho_luu_nhap", false)
                .containsEntry("cho_sua_cung_ma", false)
                .containsEntry("cho_tam_dung_han", false)
                .containsEntry("loai_phieu_hen", "CT04")
                .containsEntry("so_ngay_xu_ly", 3)
                .containsEntry("so_ngay_phuc_tap", null)
                .containsEntry("so_ngay_ban_in", null)
                .containsEntry("le_phi", "7.000đ");
        assertThat(danhSach.get(2)).containsEntry("ma_thu_tuc", "TAM_VANG")
                .containsEntry("ma_quoc_gia", "1.003677")
                .containsEntry("cho_luu_nhap", false)
                .containsEntry("cho_sua_cung_ma", false)
                .containsEntry("cho_tam_dung_han", false)
                .containsEntry("loai_phieu_hen", "CT04")
                .containsEntry("so_ngay_xu_ly", 1)
                .containsEntry("so_ngay_phuc_tap", 2)
                .containsEntry("so_ngay_ban_in", null)
                .containsEntry("le_phi", "Miễn lệ phí");
        assertThat(danhSach.get(3)).containsEntry("ma_thu_tuc", "THUONG_TRU")
                .containsEntry("ma_quoc_gia", "1.116788")
                .containsEntry("cho_luu_nhap", false)
                .containsEntry("cho_sua_cung_ma", false)
                .containsEntry("cho_tam_dung_han", true)
                .containsEntry("loai_phieu_hen", "CT04")
                .containsEntry("so_ngay_xu_ly", 7)
                .containsEntry("so_ngay_phuc_tap", null)
                .containsEntry("so_ngay_ban_in", null)
                .containsEntry("le_phi", "10.000đ");
    }

    /** T3: Chạy riêng trong schema ut_v30: dừng ở V26, thêm hồ sơ đủ 6 trạng thái rồi chạy tiếp đến V30. */
    @Test
    void v27DenV30_giuNguyenHoSoCuVaDienLoaiKetLuan() {
        flyway("ut_v30", "26").migrate();
        Date hanGiaiQuyet = Date.valueOf("2027-01-15");
        List<String> trangThaiMau = List.of("DRAFT", "SUBMITTED", "IN_REVIEW", "NEED_SUPPLEMENT", "APPROVED", "REJECTED");
        for (int i = 0; i < trangThaiMau.size(); i++) {
            String trangThai = trangThaiMau.get(i);
            String maHoSo = "DRAFT".equals(trangThai) ? null : "HS-V30-" + i;
            Date han = "DRAFT".equals(trangThai) ? null : hanGiaiQuyet;
            jdbc.update("""
                    INSERT INTO ut_v30.HO_SO (ID, MA_HO_SO, ID_THU_TUC, ID_NGUOI_NOP, TRANG_THAI,
                                              PHIEN_BAN_BIEU_MAU, HAN_GIAI_QUYET, NGUOI_TAO, NGUOI_SUA)
                    SELECT gen_random_uuid(), ?, t.ID, n.ID, ?, t.PHIEN_BAN, ?, n.ID, n.ID
                      FROM ut_v30.THU_TUC t, ut_v30.NGUOI_DUNG n
                     WHERE t.MA_THU_TUC = 'TAM_VANG' AND n.SO_CCCD = '001090000001'""",
                    maHoSo, trangThai, han);
        }

        flyway("ut_v30", "30").migrate();

        List<Map<String, Object>> sauMigration = jdbc.queryForList("""
                SELECT TRANG_THAI, HAN_GIAI_QUYET, LOAI_KET_LUAN, DE_NGHI_BAN_IN,
                       DIEN_PHUC_TAP, THOI_DIEM_GIAO_BAN_IN, THOI_DIEM_HEN_LAI
                  FROM ut_v30.HO_SO""");
        assertThat(sauMigration).hasSize(6);
        for (Map<String, Object> dong : sauMigration) {
            String trangThai = (String) dong.get("trang_thai");
            String loaiKyVong = switch (trangThai) {
                case "APPROVED" -> "DA_CAP";
                case "REJECTED" -> "TU_CHOI";
                default -> null;
            };
            assertThat(dong.get("loai_ket_luan")).isEqualTo(loaiKyVong);
            assertThat(dong.get("han_giai_quyet")).isEqualTo("DRAFT".equals(trangThai) ? null : hanGiaiQuyet);
            assertThat(dong.get("de_nghi_ban_in")).isEqualTo(false);
            assertThat(dong.get("dien_phuc_tap")).isEqualTo(false);
            assertThat(dong.get("thoi_diem_giao_ban_in")).isNull();
            assertThat(dong.get("thoi_diem_hen_lai")).isNull();
        }
    }

    /** T4: Một thủ tục tại một địa bàn (kể cả cả tỉnh, MA_XA null) chỉ có một đơn vị đang hiệu lực. */
    @Test
    void diaBanDonVi_khongChoHaiDonViCungHieuLuc() {
        UUID donViTinh = themDonVi("CSGT-IT-T4", "PHONG_CSGT", 91, null);
        UUID donViXaA = themDonVi("CAX-IT-T4A", "CONG_AN_XA", 92, 9201);
        UUID donViXaB = themDonVi("CAX-IT-T4B", "CONG_AN_XA", 92, 9201);
        try {
            String themDiaBanTinh = """
                    INSERT INTO DIA_BAN_DON_VI (ID, ID_DON_VI, MA_THU_TUC, MA_TINH, NGAY_HIEU_LUC, NGUOI_TAO, NGUOI_SUA)
                    VALUES (gen_random_uuid(), ?, 'GPLX', 91, CURRENT_DATE, ?, ?)""";
            jdbc.update(themDiaBanTinh, donViTinh, donViTinh, donViTinh);
            assertThatThrownBy(() -> jdbc.update(themDiaBanTinh, donViTinh, donViTinh, donViTinh))
                    .isInstanceOf(DataIntegrityViolationException.class);

            String themDiaBanXa = """
                    INSERT INTO DIA_BAN_DON_VI (ID, ID_DON_VI, MA_THU_TUC, MA_TINH, MA_XA, NGAY_HIEU_LUC, NGUOI_TAO, NGUOI_SUA)
                    VALUES (gen_random_uuid(), ?, 'TAM_TRU', 92, 9201, CURRENT_DATE, ?, ?)""";
            jdbc.update(themDiaBanXa, donViXaA, donViXaA, donViXaA);
            assertThatThrownBy(() -> jdbc.update(themDiaBanXa, donViXaB, donViXaB, donViXaB))
                    .isInstanceOf(DataIntegrityViolationException.class);
        } finally {
            xoaDonViVaDiaBan(donViTinh, donViXaA, donViXaB);
        }
    }

    /** T5: Đóng dòng địa bàn cũ rồi thêm đơn vị khác cùng địa bàn và thủ tục thì thêm được. */
    @Test
    void diaBanDonVi_dongDongCuThiThemDuocDonViKhac() {
        UUID donViCu = themDonVi("CAX-IT-T5A", "CONG_AN_XA", 93, 9301);
        UUID donViMoi = themDonVi("CAX-IT-T5B", "CONG_AN_XA", 93, 9301);
        try {
            jdbc.update("""
                    INSERT INTO DIA_BAN_DON_VI (ID, ID_DON_VI, MA_THU_TUC, MA_TINH, MA_XA, NGAY_HIEU_LUC, NGUOI_TAO, NGUOI_SUA)
                    VALUES (gen_random_uuid(), ?, 'TAM_TRU', 93, 9301, CURRENT_DATE - 30, ?, ?)""",
                    donViCu, donViCu, donViCu);
            jdbc.update("UPDATE DIA_BAN_DON_VI SET NGAY_HET_HIEU_LUC = CURRENT_DATE WHERE ID_DON_VI = ?", donViCu);
            assertThatCode(() -> jdbc.update("""
                    INSERT INTO DIA_BAN_DON_VI (ID, ID_DON_VI, MA_THU_TUC, MA_TINH, MA_XA, NGAY_HIEU_LUC, NGUOI_TAO, NGUOI_SUA)
                    VALUES (gen_random_uuid(), ?, 'TAM_TRU', 93, 9301, CURRENT_DATE, ?, ?)""",
                    donViMoi, donViMoi, donViMoi)).doesNotThrowAnyException();
        } finally {
            xoaDonViVaDiaBan(donViCu, donViMoi);
        }
    }

    /** T6: Địa bàn có MA_THU_TUC không tồn tại trong THU_TUC bị từ chối bởi khóa ngoại. */
    @Test
    void diaBanDonVi_tuChoiMaThuTucKhongTonTai() {
        UUID donVi = themDonVi("CAX-IT-T6", "CONG_AN_XA", 94, 9401);
        try {
            assertThatThrownBy(() -> jdbc.update("""
                    INSERT INTO DIA_BAN_DON_VI (ID, ID_DON_VI, MA_THU_TUC, MA_TINH, MA_XA, NGAY_HIEU_LUC, NGUOI_TAO, NGUOI_SUA)
                    VALUES (gen_random_uuid(), ?, 'KHONG_CO', 94, 9401, CURRENT_DATE, ?, ?)""",
                    donVi, donVi, donVi)).isInstanceOf(DataIntegrityViolationException.class);
        } finally {
            xoaDonViVaDiaBan(donVi);
        }
    }

    /** T7: LOAI_KET_LUAN chỉ nhận DA_CAP, KHONG_TIEP_NHAN, TU_CHOI hoặc null. */
    @Test
    void hoSo_tuChoiLoaiKetLuanSai() {
        UUID idHoSo = themHoSo("REJECTED");
        try {
            assertThatThrownBy(() -> jdbc.update(
                    "UPDATE HO_SO SET LOAI_KET_LUAN = 'KHONG_HOP_LE' WHERE ID = ?", idHoSo))
                    .isInstanceOf(DataIntegrityViolationException.class);
            assertThatCode(() -> jdbc.update(
                    "UPDATE HO_SO SET LOAI_KET_LUAN = 'KHONG_TIEP_NHAN' WHERE ID = ?", idHoSo))
                    .doesNotThrowAnyException();
        } finally {
            jdbc.update("DELETE FROM HO_SO WHERE ID = ?", idHoSo);
        }
    }

    /** T8: Một hồ sơ chỉ có một lần tạm dừng hạn đang mở; đóng lần đầu thì thêm được lần sau. */
    @Test
    void tamDungHan_chiMotLanDangMoMoiHoSo() {
        UUID idHoSo = themHoSo("IN_REVIEW");
        UUID idLanDau = UUID.randomUUID();
        try {
            String themTamDung = """
                    INSERT INTO TAM_DUNG_HAN_HO_SO (ID, ID_HO_SO, SO_CONG_VAN, LY_DO, THOI_DIEM_BAT_DAU, NGUOI_TAO, NGUOI_SUA)
                    VALUES (?, ?, 'CV-01', 'Chờ UBND xã xác nhận chỗ ở', now(), ?, ?)""";
            jdbc.update(themTamDung, idLanDau, idHoSo, idHoSo, idHoSo);
            assertThatThrownBy(() -> jdbc.update(themTamDung, UUID.randomUUID(), idHoSo, idHoSo, idHoSo))
                    .isInstanceOf(DataIntegrityViolationException.class);
            jdbc.update("UPDATE TAM_DUNG_HAN_HO_SO SET THOI_DIEM_KET_THUC = now() WHERE ID = ?", idLanDau);
            assertThatCode(() -> jdbc.update(themTamDung, UUID.randomUUID(), idHoSo, idHoSo, idHoSo))
                    .doesNotThrowAnyException();
        } finally {
            jdbc.update("DELETE FROM TAM_DUNG_HAN_HO_SO WHERE ID_HO_SO = ?", idHoSo);
            jdbc.update("DELETE FROM HO_SO WHERE ID = ?", idHoSo);
        }
    }

    /** T9: Trùng mục cần sửa trong cùng một lần bị từ chối; sang lần 2 thêm được; LOAI_MUC chỉ nhận TRUONG/GIAY_TO. */
    @Test
    void yeuCauHoanThien_khongChoTrungMucTrongCungMotLan() {
        UUID idHoSo = themHoSo("NEED_SUPPLEMENT");
        try {
            String themMuc = """
                    INSERT INTO YEU_CAU_HOAN_THIEN (ID, ID_HO_SO, LAN, LOAI_MUC, MA_MUC, LY_DO, CACH_SUA, NGUOI_TAO, NGUOI_SUA)
                    VALUES (gen_random_uuid(), ?, ?, ?, ?, 'Thiếu thông tin', 'Bổ sung đầy đủ', ?, ?)""";
            jdbc.update(themMuc, idHoSo, 1, "TRUONG", "hoTen", idHoSo, idHoSo);
            assertThatThrownBy(() -> jdbc.update(themMuc, idHoSo, 1, "TRUONG", "hoTen", idHoSo, idHoSo))
                    .isInstanceOf(DataIntegrityViolationException.class);
            assertThatCode(() -> jdbc.update(themMuc, idHoSo, 2, "TRUONG", "hoTen", idHoSo, idHoSo))
                    .doesNotThrowAnyException();
            assertThatCode(() -> jdbc.update(themMuc, idHoSo, 1, "GIAY_TO", "CT01", idHoSo, idHoSo))
                    .doesNotThrowAnyException();
            assertThatThrownBy(() -> jdbc.update(themMuc, idHoSo, 1, "TEP", "CT01", idHoSo, idHoSo))
                    .isInstanceOf(DataIntegrityViolationException.class);
        } finally {
            jdbc.update("DELETE FROM YEU_CAU_HOAN_THIEN WHERE ID_HO_SO = ?", idHoSo);
            jdbc.update("DELETE FROM HO_SO WHERE ID = ?", idHoSo);
        }
    }

    /** T10: KET_QUA và THOI_DIEM_PHAN_HOI phải đi cùng nhau; NOI_DUNG không được có khi chưa có KET_QUA. */
    @Test
    void kiemTraXacMinh_ketQuaVaThoiDiemPhanHoiPhaiDiCungNhau() {
        UUID idHoSo = themHoSo("IN_REVIEW");
        Timestamp thoiDiem = Timestamp.from(Instant.now());
        try {
            String themXacMinh = """
                    INSERT INTO KIEM_TRA_XAC_MINH (ID, ID_HO_SO, LOAI, NGUON, THOI_DIEM_KIEM_TRA,
                                                   KET_QUA, NOI_DUNG, THOI_DIEM_PHAN_HOI, NGUOI_TAO, NGUOI_SUA)
                    VALUES (gen_random_uuid(), ?, 'CHO_O', 'UBND xã', ?, ?, ?, ?, ?, ?)""";
            assertThatCode(() -> jdbc.update(themXacMinh, idHoSo, thoiDiem, null, null, null, idHoSo, idHoSo))
                    .doesNotThrowAnyException();
            assertThatCode(() -> jdbc.update(themXacMinh, idHoSo, thoiDiem, "DAT", "Khớp", thoiDiem, idHoSo, idHoSo))
                    .doesNotThrowAnyException();
            assertThatThrownBy(() -> jdbc.update(themXacMinh, idHoSo, thoiDiem, "DAT", null, null, idHoSo, idHoSo))
                    .isInstanceOf(DataIntegrityViolationException.class);
            assertThatThrownBy(() -> jdbc.update(themXacMinh, idHoSo, thoiDiem, null, null, thoiDiem, idHoSo, idHoSo))
                    .isInstanceOf(DataIntegrityViolationException.class);
            assertThatThrownBy(() -> jdbc.update(themXacMinh, idHoSo, thoiDiem, null, "Chưa có kết luận", null, idHoSo, idHoSo))
                    .isInstanceOf(DataIntegrityViolationException.class);
            assertThatThrownBy(() -> jdbc.update(themXacMinh, idHoSo, thoiDiem, "SAI", null, thoiDiem, idHoSo, idHoSo))
                    .isInstanceOf(DataIntegrityViolationException.class);
        } finally {
            jdbc.update("DELETE FROM KIEM_TRA_XAC_MINH WHERE ID_HO_SO = ?", idHoSo);
            jdbc.update("DELETE FROM HO_SO WHERE ID = ?", idHoSo);
        }
    }

    /** Chạy riêng trong schema ut_v31: hồ sơ cũ giữ nguyên biểu mẫu; quản trị đang có bản nháp và bản đã xóa với số lớn hơn. */
    @Test
    void v31_themPhienBanMoiVaGiuBieuMauCuaHoSoCu() {
        flyway("ut_v31", "30").migrate();
        String sqlHoSo = """
                SELECT t.MA_THU_TUC, h.TRANG_THAI, h.DU_LIEU_TO_KHAI::text AS TO_KHAI, b.PHIEN_BAN, b.BIEU_MAU_JSON::text AS BIEU_MAU
                  FROM ut_v31.HO_SO h JOIN ut_v31.THU_TUC t ON t.ID = h.ID_THU_TUC
                  JOIN ut_v31.BIEU_MAU_THU_TUC b ON b.ID_THU_TUC = h.ID_THU_TUC AND b.PHIEN_BAN = h.PHIEN_BAN_BIEU_MAU
                 ORDER BY t.MA_THU_TUC""";
        jdbc.update("""
                INSERT INTO ut_v31.HO_SO (ID, ID_THU_TUC, ID_NGUOI_NOP, TRANG_THAI, DU_LIEU_TO_KHAI, PHIEN_BAN_BIEU_MAU, NGUOI_TAO, NGUOI_SUA)
                SELECT gen_random_uuid(), t.ID, n.ID, 'DRAFT', '{"truongHop":"THEO_DANH_SACH"}', t.PHIEN_BAN, n.ID, n.ID
                  FROM ut_v31.THU_TUC t, ut_v31.NGUOI_DUNG n WHERE n.SO_CCCD = '001090000001'""");
        jdbc.update("""
                INSERT INTO ut_v31.BIEU_MAU_THU_TUC (ID, ID_THU_TUC, PHIEN_BAN, TRANG_THAI, BIEU_MAU_JSON, NGUOI_TAO, NGUOI_SUA)
                SELECT gen_random_uuid(), ID, 50, 'DRAFT', '{}', NGUOI_SUA, NGUOI_SUA FROM ut_v31.THU_TUC WHERE MA_THU_TUC = 'TAM_TRU'""");
        jdbc.update("UPDATE ut_v31.THU_TUC SET PHIEN_BAN_DA_XOA = 60 WHERE MA_THU_TUC = 'GPLX'");
        List<Map<String, Object>> hoSoTruoc = jdbc.queryForList(sqlHoSo);
        assertThat(hoSoTruoc).hasSize(4);

        flyway("ut_v31", "31").migrate();

        assertThat(jdbc.queryForList(sqlHoSo)).isEqualTo(hoSoTruoc);
        for (Map<String, Object> hoSo : hoSoTruoc) {
            String maThuTuc = (String) hoSo.get("ma_thu_tuc");
            int phienBanCu = (int) hoSo.get("phien_ban");
            int phienBanMoi = switch (maThuTuc) {
                case "TAM_TRU" -> 51;
                case "GPLX" -> 61;
                default -> phienBanCu + 1;
            };
            assertThat(jdbc.queryForObject("""
                    SELECT b.TRANG_THAI FROM ut_v31.BIEU_MAU_THU_TUC b JOIN ut_v31.THU_TUC t ON t.ID = b.ID_THU_TUC
                     WHERE t.MA_THU_TUC = ? AND b.PHIEN_BAN = ?""", String.class, maThuTuc, phienBanCu)).as(maThuTuc).isEqualTo("ARCHIVED");
            assertThat(jdbc.queryForList("""
                    SELECT b.PHIEN_BAN FROM ut_v31.BIEU_MAU_THU_TUC b JOIN ut_v31.THU_TUC t ON t.ID = b.ID_THU_TUC
                     WHERE t.MA_THU_TUC = ? AND b.TRANG_THAI = 'ACTIVE' AND b.PHIEN_BAN = t.PHIEN_BAN
                       AND b.BIEU_MAU_JSON = t.BIEU_MAU_JSON AND b.BIEU_MAU_JSON::text NOT LIKE '%open-api.vn%'
                       AND b.BIEU_MAU_JSON::text LIKE '%"/tinh-thanh"%'""", Integer.class, maThuTuc)).as(maThuTuc).containsExactly(phienBanMoi);
        }
    }

    @Test
    void hoSo_tuChoiTrangThaiCu() {
        assertThatThrownBy(() -> themHoSo("SUPPLEMENT_REQUIRED")).isInstanceOf(DataIntegrityViolationException.class);
    }

    /** Chạy riêng trong một schema: dừng ở V11, tạo hồ sơ của phiên bản cũ rồi mới chạy tới V14. */
    @Test
    void UT_188_V14_backfillsVersionsOfExistingApplications() {
        flyway("11").migrate();
        for (int phienBan = 1; phienBan <= 3; phienBan++) {
            jdbc.update("""
                    INSERT INTO ut188.HO_SO (ID, ID_THU_TUC, ID_NGUOI_NOP, TRANG_THAI, PHIEN_BAN_BIEU_MAU, NGUOI_TAO, NGUOI_SUA)
                    SELECT gen_random_uuid(), t.ID, n.ID, 'DRAFT', ?, n.ID, n.ID
                      FROM ut188.THU_TUC t, ut188.NGUOI_DUNG n
                     WHERE t.MA_THU_TUC = 'TAM_TRU' AND n.SO_CCCD = '001090000001'""", phienBan);
        }
        flyway("14").migrate();

        int dangApDung = jdbc.queryForObject("SELECT PHIEN_BAN FROM ut188.THU_TUC WHERE MA_THU_TUC = 'TAM_TRU'", Integer.class);
        assertThat(jdbc.queryForList("""
                SELECT b.PHIEN_BAN || ' ' || b.TRANG_THAI FROM ut188.BIEU_MAU_THU_TUC b
                  JOIN ut188.THU_TUC t ON t.ID = b.ID_THU_TUC
                 WHERE t.MA_THU_TUC = 'TAM_TRU' AND b.PHIEN_BAN <= 3 ORDER BY b.PHIEN_BAN""", String.class))
                .containsExactly(java.util.stream.IntStream.rangeClosed(1, 3)
                        .mapToObj(v -> v + (v == dangApDung ? " ACTIVE" : " ARCHIVED")).toArray(String[]::new));
        assertThatThrownBy(() -> jdbc.update("""
                UPDATE ut188.HO_SO SET PHIEN_BAN_BIEU_MAU = 99""")).isInstanceOf(DataIntegrityViolationException.class);
    }

    private Flyway flyway(String target) {
        return flyway("ut188", target);
    }

    private Flyway flyway(String schema, String target) {
        return Flyway.configure().dataSource(dataSource).schemas(schema).defaultSchema(schema)
                .locations("filesystem:../../database/migrations").target(target).load();
    }
}
