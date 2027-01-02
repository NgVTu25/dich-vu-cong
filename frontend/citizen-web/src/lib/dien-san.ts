/*
 * Điền sẵn và khóa ô tờ khai từ dữ liệu dân cư (F-CIT-009, API-CIT-010). Backend cũng ghi đè các trường này khi
 * lưu/nộp. Khóa phải đặt cả trên định nghĩa biểu mẫu vì ô chọn đọc lại cờ disabled mỗi lần vẽ.
 */
import type { DuLieuToKhai } from "./types";

type DieuKien = { khoa: string; bang: string } | null;

export type TruongDienSan = { khoa: string; giaTri: unknown; khoaSua: boolean; dienKhi: DieuKien; dieuKien: DieuKien };

type OBieuMau = {
  visible: boolean;
  disabled: boolean;
  component: { disabled?: boolean };
  dataValue: unknown;
  setValue: (giaTri: unknown) => unknown;
  redraw: () => unknown;
  /** Chỉ có ở ô chọn: tải danh sách lựa chọn. */
  activate?: () => unknown;
};

export type BieuMauDienSan = {
  submission: { data: DuLieuToKhai };
  getComponent: (khoa: string) => OBieuMau | undefined;
};

const thoaDieuKien = (dieuKien: DieuKien, duLieu: DuLieuToKhai) =>
  !dieuKien || String(duLieu[dieuKien.khoa] ?? "").trim() === dieuKien.bang;

const dangTrong = (giaTri: unknown) => giaTri === null || giaTri === undefined || String(giaTri).trim() === "";

function datKhoa(o: OBieuMau, khoa: boolean) {
  o.component.disabled = khoa;
  o.disabled = khoa;
  o.redraw();
}

/**
 * Gọi lại mỗi khi tờ khai đổi. `daKhoa` và `daDien` nhớ các ô đã khóa hoặc đã điền để trả lại khi điều kiện hết
 * đúng. Ô cho sửa chỉ điền một lần và chỉ trên tờ khai mới, nếu không người dân xóa trống sẽ bị điền lại.
 */
export function apDungDienSan(
  bieuMau: BieuMauDienSan,
  danhSachTruong: TruongDienSan[],
  daKhoa: Set<string>,
  daDien: Map<string, unknown>,
  toKhaiMoi: boolean,
) {
  const duLieu = bieuMau.submission.data;
  for (const khoa of new Set(danhSachTruong.map((t) => t.khoa))) {
    const o = bieuMau.getComponent(khoa);
    // Form.io xóa giá trị của ô đang ẩn; ghi lại thì sự kiện thay đổi sẽ lặp vô hạn.
    if (!o?.visible) continue;
    const truong = danhSachTruong.find(
      (t) => t.khoa === khoa && thoaDieuKien(t.dienKhi, duLieu) && thoaDieuKien(t.dieuKien, duLieu),
    );
    if (truong?.khoaSua) {
      // Chỉ ghi khi khác, nếu không sự kiện thay đổi sẽ lặp vô hạn.
      if (JSON.stringify(o.dataValue) !== JSON.stringify(truong.giaTri)) o.setValue(truong.giaTri);
      if (!o.disabled) {
        datKhoa(o, true);
        // Ô bị khóa không mở ra được để tự tải danh sách, nên thiếu dòng này sẽ hiện mã thay vì tên.
        o.activate?.();
      }
      daKhoa.add(khoa);
    } else if (truong) {
      if (!daDien.has(khoa)) {
        if (toKhaiMoi && dangTrong(o.dataValue)) {
          daDien.set(khoa, truong.giaTri);
          o.setValue(truong.giaTri);
        } else if (!toKhaiMoi && o.dataValue === truong.giaTri) {
          // Nháp mở lại còn giá trị đã điền lần trước: nhớ để xóa khi chuyển sang khai hộ.
          daDien.set(khoa, truong.giaTri);
        }
      }
    } else if (daKhoa.delete(khoa)) {
      if (!dangTrong(o.dataValue)) o.setValue("");
      datKhoa(o, false); // Vẽ lại sau khi xóa để ô chọn không còn hiện giá trị cũ.
    } else if (daDien.has(khoa)) {
      if (o.dataValue === daDien.get(khoa)) o.setValue("");
      daDien.delete(khoa);
    }
  }
}
