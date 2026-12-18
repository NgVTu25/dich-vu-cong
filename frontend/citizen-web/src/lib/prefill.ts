/*
 * Điền sẵn và khóa trường tờ khai từ dữ liệu dân cư (DD-SCR-CIT-003 bước 3.1, 3.2). Backend cũng ghi đè các trường
 * này khi lưu/nộp. Khóa phải đặt cả trên định nghĩa schema vì ô chọn đọc lại cờ disabled mỗi lần vẽ.
 */
import type { ApplicationFormData, PrefillCond, PrefillField } from "./types";

type FormioComponent = {
  disabled: boolean;
  component: { disabled?: boolean };
  dataValue: unknown;
  setValue: (value: unknown) => unknown;
  redraw: () => unknown;
};

export type PrefillTarget = {
  submission: { data: ApplicationFormData };
  getComponent: (key: string) => FormioComponent | undefined;
};

export function holds(cond: PrefillCond | null, data: ApplicationFormData): boolean {
  if (!cond) return true;
  const v = data[cond.key];
  if (v === null || v === undefined || typeof v === "object") return false;
  return String(v).trim() === cond.eq;
}

export function conditionKeys(fields: PrefillField[]): Set<string> {
  const keys = new Set<string>();
  for (const f of fields) {
    if (f.prefillWhen) keys.add(f.prefillWhen.key);
    if (f.when) keys.add(f.when.key);
  }
  return keys;
}

function setLocked(component: FormioComponent, locked: boolean): void {
  component.component.disabled = locked;
  component.disabled = locked;
  component.redraw();
}

function isEmpty(v: unknown): boolean {
  return v === null || v === undefined || (typeof v === "string" && v.trim() === "");
}

export function applyPrefill(form: PrefillTarget, fields: PrefillField[], locked: Set<string>): void {
  const data = form.submission.data;
  const byKey = new Map<string, PrefillField[]>();
  for (const f of fields) byKey.set(f.key, [...(byKey.get(f.key) ?? []), f]);

  byKey.forEach((items, key) => {
    const component = form.getComponent(key);
    if (!component) return;
    const active = items.find((f) => holds(f.prefillWhen, data) && holds(f.when, data));
    if (active) {
      const shouldLock = active.lock !== false;
      if (shouldLock) {
        if (JSON.stringify(component.dataValue) !== JSON.stringify(active.value)) component.setValue(active.value);
        if (!component.disabled) setLocked(component, true);
        locked.add(key);
      } else {
        if (locked.has(key)) {
          setLocked(component, false);
          locked.delete(key);
        }
        if (isEmpty(component.dataValue)) component.setValue(active.value);
      }
    } else if (locked.has(key)) {
      setLocked(component, false);
      if (!isEmpty(component.dataValue)) component.setValue("");
      locked.delete(key);
    }
  });
}
