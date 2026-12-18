/* Khung chung của mọi trang: trạng thái đăng nhập, Header, chân trang. */
import type { Metadata } from "next";
import "./globals.css";
import { AuthProvider } from "@/components/AuthProvider";
import { Header } from "@/components/Header";

export const metadata: Metadata = {
  title: "Cổng Dịch vụ công - Phân hệ người dân",
  description: "Hệ thống Giải quyết Thủ tục Hành chính Trực tuyến",
};

export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html lang="vi" className="h-full antialiased">
      <body className="flex min-h-full flex-col bg-[#F7F5F0] text-[#1C1917]">
        <AuthProvider>
          <Header />
          <main className="mx-auto w-full max-w-6xl flex-1 px-4 py-6">{children}</main>
        </AuthProvider>
        <footer className="border-t-[3px] border-[#D4A017] bg-[#7A1111] py-4 text-xs text-[#F5EDE4]">
          <div className="mx-auto flex max-w-6xl flex-col items-center justify-between gap-1 px-4 sm:flex-row">
            <span className="font-semibold">CỔNG DỊCH VỤ CÔNG TRỰC TUYẾN · PHÂN HỆ CÔNG DÂN</span>
            <span className="text-[#F6E7B8]/90">Hệ thống giải quyết thủ tục hành chính — Môi trường học tập</span>
          </div>
        </footer>
      </body>
    </html>
  );
}
