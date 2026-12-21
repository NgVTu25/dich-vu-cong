/* Thanh tiêu đề tĩnh dùng chung cho phân hệ công dân. */
import Link from "next/link";

export function Header() {
  return (
    <header className="border-b-[3px] border-[#D4A017] bg-[#A61C1C] text-white shadow-sm">
      <div className="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-3 px-4 py-3">
        <Link href="/" className="leading-tight">
          <div className="font-official text-lg font-bold tracking-wide">CỔNG DỊCH VỤ CÔNG</div>
          <div className="text-[11px] uppercase tracking-wider text-[#F6E7B8]">Phân hệ công dân</div>
        </Link>
        <nav className="flex items-center gap-3 text-sm font-medium">
          <Link href="/" className="rounded px-2.5 py-1.5 hover:bg-[#851414]">Trang chủ</Link>
        </nav>
      </div>
    </header>
  );
}
