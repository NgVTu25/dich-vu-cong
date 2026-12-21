/* Khung chung của mọi trang phân hệ cán bộ: AuthProvider, Header và chân trang. */
import type { Metadata } from "next";
import "./globals.css";
import { AuthProvider } from "@/components/AuthProvider";
import { Header } from "@/components/Header";

export const metadata: Metadata = {
  title: "Cổng Cán bộ - Hệ thống Giải quyết TTHC",
  description: "Cổng tiếp nhận, đối chiếu và xử lý hồ sơ nghiệp vụ",
};

export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html lang="vi" className="h-full antialiased">
      <body className="flex min-h-full flex-col bg-[#F1F5F9] text-[#172030]">
        <AuthProvider>
          <Header />
          <main className="mx-auto w-full max-w-6xl flex-1 px-4 py-6">{children}</main>
        </AuthProvider>
        <footer className="border-t-[3px] border-[#C9971A] bg-[#0F2342] py-4 text-xs text-[#E2E8F0]">
          <div className="mx-auto flex max-w-6xl flex-col items-center justify-between gap-1 px-4 sm:flex-row">
            <span className="font-semibold">CỔNG CÁN BỘ · GIẢI QUYẾT THỦ TỤC HÀNH CHÍNH</span>
            <span className="text-[#CBD5E1]">Phân hệ nghiệp vụ nội bộ</span>
          </div>
        </footer>
      </body>
    </html>
  );
}
