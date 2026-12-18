/* Các thành phần giao diện chuẩn dùng lại trong cổng dịch vụ công người dân. */
export function Field({
  label,
  error,
  ...props
}: React.InputHTMLAttributes<HTMLInputElement> & { label: string; error?: string }) {
  return (
    <label className="block text-sm">
      <span className="mb-1 block font-semibold text-[#292524]">{label}</span>
      <input
        {...props}
        aria-invalid={error ? true : undefined}
        className={`w-full rounded border bg-white px-3 py-2 text-[#1C1917] outline-none transition-colors focus:border-[#A61C1C] focus:ring-2 focus:ring-[#A61C1C]/20 disabled:bg-[#F5F2EB] disabled:text-[#57534E] ${
          error ? "border-[#B91C1C]" : "border-[#D6CFC2]"
        }`}
      />
      {error && <span className="mt-1 block text-xs font-medium text-[#B91C1C]">{error}</span>}
    </label>
  );
}

export function SelectField({
  label,
  error,
  children,
  ...props
}: React.SelectHTMLAttributes<HTMLSelectElement> & { label: string; error?: string }) {
  return (
    <label className="block text-sm">
      <span className="mb-1 block font-semibold text-[#292524]">{label}</span>
      <select
        {...props}
        aria-invalid={error ? true : undefined}
        className={`w-full rounded border bg-white px-3 py-2 text-[#1C1917] outline-none transition-colors focus:border-[#A61C1C] focus:ring-2 focus:ring-[#A61C1C]/20 disabled:bg-[#F5F2EB] disabled:text-[#57534E] ${
          error ? "border-[#B91C1C]" : "border-[#D6CFC2]"
        }`}
      >
        {children}
      </select>
      {error && <span className="mt-1 block text-xs font-medium text-[#B91C1C]">{error}</span>}
    </label>
  );
}

export function Notice({ children }: { children: React.ReactNode }) {
  return (
    <div
      role="status"
      data-testid="form-notice"
      className="rounded border border-[#86EFAC] border-l-4 border-l-[#166534] bg-[#F0FDF4] px-3.5 py-2.5 text-sm text-[#166534]"
    >
      {children}
    </div>
  );
}

export function Alert({ children }: { children: React.ReactNode }) {
  return (
    <div
      role="alert"
      data-testid="form-error"
      className="rounded border border-[#FCA5A5] border-l-4 border-l-[#A61C1C] bg-[#FEF2F2] px-3.5 py-2.5 text-sm text-[#991B1B]"
    >
      {children}
    </div>
  );
}

export function Button(props: React.ButtonHTMLAttributes<HTMLButtonElement>) {
  return (
    <button
      {...props}
      className={`rounded border border-[#8B1515] bg-[#A61C1C] px-4 py-2 text-sm font-semibold text-white transition-colors hover:bg-[#851414] disabled:opacity-60 ${
        props.className ?? ""
      }`}
    />
  );
}
