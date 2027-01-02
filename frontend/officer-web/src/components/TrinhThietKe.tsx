/*
 * Trình thiết kế kéo thả, bọc <FormBuilder> của @formio/react (SCR-OFF-009). Trang phải nạp qua TrinhThietKeLazy vì
 * Form.io cần window. Cấu hình và biểu mẫu ban đầu giữ nguyên tham chiếu, nếu không trình thiết kế bị dựng lại.
 */
"use client";

import { useRef, useState } from "react";
import { Formio } from "@formio/js";
import { FormBuilder } from "@formio/react";
import "@formio/js/dist/formio.form.min.css";
import "@formio/js/dist/formio.builder.min.css";
import "@/app/formio.css";
import type { BieuMauJson } from "@/lib/types";

// Form.io ghép địa chỉ bắt đầu bằng "/" (danh mục /tinh-thanh) vào https://api.form.io nếu không đặt lại.
Formio.setBaseUrl(window.location.origin);

// Đúng 13 loại mà API-OFF-018 cho phép (BM-03).
const TRUONG_NHAP = [
  "textfield",
  "textarea",
  "number",
  "datetime",
  "select",
  "selectboxes",
  "radio",
  "checkbox",
  "email",
];
const BO_CUC = ["panel", "columns", "datagrid", "htmlelement"];

const an = (...khoa: string[]) => khoa.map((key) => ({ key, ignore: true }));
// Ẩn mọi ô nhập mã lệnh: API từ chối biểu mẫu có mã lệnh (BM-06).
const AN_CHUNG = an(
  "logic",
  "customConditional-js",
  "customDefaultValue-js",
  "calculateValue-js",
  "custom-validation-js",
  "json-validation-json",
  "customOptions",
);
const AN_RIENG: Record<string, ReturnType<typeof an>> = {
  datetime: an("panel-disable-function"),
  select: an("data.custom", "data.resource", "data.json"),
  htmlelement: an("attrs"),
};

const nhom = (title: string, loai: string[], weight: number) => ({
  title,
  weight,
  default: weight === 0,
  components: Object.fromEntries(loai.map((l) => [l, true])),
});

const CAU_HINH = {
  noDefaultSubmitButton: true,
  builder: {
    basic: false,
    advanced: false,
    data: false,
    layout: false,
    premium: false,
    resource: false,
    truongNhap: nhom("Trường nhập", TRUONG_NHAP, 0),
    boCuc: nhom("Bố cục", BO_CUC, 10),
  },
  editForm: Object.fromEntries([...TRUONG_NHAP, ...BO_CUC].map((l) => [l, [...AN_CHUNG, ...(AN_RIENG[l] ?? [])]])),
};

type Builder = { instance: { form: BieuMauJson } };

export default function TrinhThietKe({
  bieuMauBanDau,
  onDoi,
}: {
  bieuMauBanDau: BieuMauJson;
  onDoi: (bieuMau: BieuMauJson, daDoi: boolean) => void;
}) {
  const goc = useRef("");
  const [banDau] = useState(() => structuredClone(bieuMauBanDau));
  // Form.io gắn bộ phát sự kiện vào object cấu hình: dùng chung thì lần mở sau dính listener của lần trước.
  const [cauHinh] = useState(() => structuredClone(CAU_HINH));
  const [ghiGoc] = useState(() => (builder: unknown) => {
    goc.current = JSON.stringify((builder as Builder).instance.form.components);
  });

  return (
    <div className="formio-scope" data-testid="trinh-thiet-ke">
      <FormBuilder
        initialForm={banDau as never}
        options={cauHinh as never}
        onBuilderReady={ghiGoc as never}
        onChange={(form) => {
          const moi = form as unknown as BieuMauJson;
          // Form.io báo cả khi không đổi gì nên so JSON với bản lúc mới dựng.
          onDoi(moi, JSON.stringify(moi.components) !== goc.current);
        }}
      />
    </div>
  );
}
