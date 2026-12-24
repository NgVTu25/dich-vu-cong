/* Một phần tử của THU_TUC.GIAY_TO_YEU_CAU. Thiếu batBuoc thì báo lỗi khi đọc, không ngầm coi là không bắt buộc. */
package vn.tthc.citizen.domain;

import java.util.List;

public record GiayToYeuCau(String maGiayTo, String tenGiayTo, boolean batBuoc, List<String> loaiTep, Integer dungLuongToiDaKb) {}
