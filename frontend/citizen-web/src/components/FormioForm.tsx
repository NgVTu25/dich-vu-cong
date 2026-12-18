/*
 * Bọc <Form> của @formio/react. Không import trực tiếp từ trang (Form.io cần window): dùng FormioFormLazy. Giữ
 * options và callback cố định (useMemo, useCallback) vì <Form> tạo lại biểu mẫu khi chúng đổi. Chỉ nạp dữ liệu sau
 * khi form dựng xong, nếu không ô tỉnh/xã tải muộn sẽ xóa dữ liệu vừa nhập.
 */
"use client";

import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { Form } from "@formio/react";
import "@formio/js/dist/formio.form.min.css";
import "@/app/formio.css";
import type { ApplicationFormData } from "@/lib/types";
import type { PrefillTarget } from "@/lib/prefill";

export type FormioInstance = {
  submit: () => Promise<unknown>;
  submission: { data: ApplicationFormData };
  ready: Promise<unknown>;
  setSubmission: (submission: { data: ApplicationFormData }) => Promise<unknown>;
  setAlert: (type: false) => void;
  getComponent: PrefillTarget["getComponent"];
};

export type FormioFormProps = {
  schema: Record<string, unknown>;
  submission?: { data: ApplicationFormData };
  readOnly?: boolean;
  onReady?: (instance: FormioInstance) => void;
  onChange?: (data: ApplicationFormData) => void;
};

const REQUIRED_LABEL_SUFFIX = /\s*:?\s*(?:\(\*\)|\*)\s*$/;

function stripDuplicateRequiredMarks(node: unknown): unknown {
  if (Array.isArray(node)) return node.map(stripDuplicateRequiredMarks);
  if (!node || typeof node !== "object") return node;
  const obj = node as Record<string, unknown>;
  let changed = false;
  const out: Record<string, unknown> = {};
  for (const [k, v] of Object.entries(obj)) {
    const next = typeof v === "object" && v !== null ? stripDuplicateRequiredMarks(v) : v;
    if (next !== v) changed = true;
    out[k] = next;
  }
  const validate = out.validate as { required?: unknown } | undefined;
  if (validate?.required === true && typeof out.label === "string") {
    const cleaned = out.label.replace(REQUIRED_LABEL_SUFFIX, "");
    if (cleaned !== out.label) {
      out.label = cleaned;
      changed = true;
    }
  }
  return changed ? out : node;
}

export default function FormioForm({ schema, submission, readOnly, onReady, onChange }: FormioFormProps) {
  const options = useMemo(() => ({ readOnly, noAlerts: false }), [readOnly]);
  const normalizedSchema = useMemo(
    () => stripDuplicateRequiredMarks(schema) as Record<string, unknown>,
    [schema],
  );
  const onReadyRef = useRef(onReady);
  const submissionRef = useRef(submission);
  useEffect(() => {
    onReadyRef.current = onReady;
    submissionRef.current = submission;
  }, [onReady, submission]);
  const [ready, setReady] = useState(false);

  const handleReady = useCallback((created: unknown) => {
    const instance = created as FormioInstance;
    instance.ready
      .then(() => (submissionRef.current ? instance.setSubmission(submissionRef.current) : undefined))
      .then(() => {
        setReady(true);
        onReadyRef.current?.(instance);
      });
  }, []);

  return (
    <div
      className={`formio-scope ${ready ? "" : "pointer-events-none opacity-50"}`}
      data-testid="formio-form"
      data-ready={ready}
    >
      {!ready && <p className="text-sm text-gray-500">Đang tải biểu mẫu...</p>}
      <Form
        src={normalizedSchema as never}
        options={options}
        onFormReady={handleReady}
        onChange={(value: { data?: ApplicationFormData }) => {
          if (value?.data) onChange?.(value.data);
        }}
      />
    </div>
  );
}
