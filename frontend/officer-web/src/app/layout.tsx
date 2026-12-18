/* Khung chung của mọi trang: trạng thái đăng nhập, Header, chân trang. */
import type { Metadata } from "next";
import "./globals.css";
import { AuthProvider } from "@/components/AuthProvider";
import { Header } from "@/components/Header";

export const metadata: Metadata = {
  title: "Cổng Dịch vụ công - Phân hệ cán bộ",
  description: "Hệ thống Tiếp nhận và Giải quyết Thủ tục Hành chính",
};

export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html lang="vi" className="h-full antialiased">
      <body className="flex min-h-full flex-col bg-[#F4F6F9] text-[#172030]">
        <AuthProvider>
          <Header />
          <main className="mx-auto w-full max-w-6xl flex-1 px-4 py-6">{children}</main>
        </AuthProvider>
        <footer className="border-t-[3px] border-[#D4A017] bg-[#0F2342] py-4 text-xs text-slate-200">
          <div className="mx-auto flex max-w-6xl flex-col items-center justify-between gap-1 px-4 sm:flex-row">
            <span className="font-semibold">CỔNG DỊCH VỤ CÔNG TRỰC TUYẾN · PHÂN HỆ CÁN BỘ</span>
            <span className="text-[#F6E7B8]/90">Hệ thống nghiệp vụ tiếp nhận & giải quyết TTHC</span>
          </div>
        </footer>
      </body>
    </html>
  );
}
