/*
 * Tờ khai chỉ đọc, bọc <Form> của @formio/react. Trang phải nạp qua BieuMauLazy vì Form.io cần window. options và onFormReady giữ
 * nguyên tham chiếu vì <Form> dựng lại cả biểu mẫu khi chúng đổi.
 */
"use client";

import { useCallback, useMemo, useState } from "react";
import { Formio } from "@formio/js";
import { Form } from "@formio/react";
import "@formio/js/dist/formio.form.min.css";
import "@/app/formio.css";
import type { DuLieuToKhai } from "@/lib/types";

type BieuMauFormio = {
  submit: () => Promise<unknown>;
  ready: Promise<unknown>;
  setSubmission: (submission: { data: DuLieuToKhai }) => Promise<unknown>;
};

type Props = {
  bieuMau: Record<string, unknown>;
  duLieuToKhai: DuLieuToKhai;
  /** Xem trước biểu mẫu: cho nhập và kiểm tra thử, không gửi đi đâu. */
  nhapThu?: boolean;
  onSanSang?: (formio: { submit: () => Promise<unknown> }) => void;
};

// Form.io ghép địa chỉ bắt đầu bằng "/" (danh mục /tinh-thanh) vào https://api.form.io nếu không đặt lại.
Formio.setBaseUrl(window.location.origin);

const CHI_DOC = { readOnly: true };
const NHAP_THU = {};
const DAU_BAT_BUOC = /\s*:?\s*(?:\(\*\)|\*)\s*$/;

/** Form.io tự thêm dấu * cho ô bắt buộc, nên bỏ dấu (*) có sẵn trong nhãn. */
function boDauBatBuocThua(bieuMau: Record<string, unknown>) {
  return JSON.parse(JSON.stringify(bieuMau), (_, nut) =>
    nut?.validate?.required === true && typeof nut.label === "string"
      ? { ...nut, label: nut.label.replace(DAU_BAT_BUOC, "") }
      : nut,
  );
}

export default function BieuMau({ bieuMau, duLieuToKhai, nhapThu, onSanSang }: Props) {
  const [sanSang, setSanSang] = useState(false);
  const src = useMemo(() => boDauBatBuocThua(bieuMau), [bieuMau]);

  const khiDungXong = useCallback(
    async (instance: unknown) => {
      const formio = instance as BieuMauFormio;
      // Nạp sau khi các ô chọn tải xong danh sách, nếu không ô tỉnh/xã tải muộn sẽ xóa giá trị vừa nạp.
      await formio.ready;
      await formio.setSubmission({ data: duLieuToKhai });
      setSanSang(true);
      onSanSang?.(formio);
    },
    [duLieuToKhai, onSanSang],
  );

  return (
    <div className="formio-scope" data-testid="formio-form" data-ready={sanSang}>
      {!sanSang && (
        <p role="status" className="mb-3 text-sm">
          Đang tải biểu mẫu...
        </p>
      )}
      <div inert={!sanSang} className={sanSang ? "" : "opacity-50"}>
        <Form src={src} options={nhapThu ? NHAP_THU : CHI_DOC} onFormReady={khiDungXong} />
      </div>
    </div>
  );
}
