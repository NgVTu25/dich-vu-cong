import type { Metadata } from "next";
import "./globals.css";

export const metadata: Metadata = {
  title: "Dịch vụ công - Phân hệ người dân",
};

export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html lang="vi" className="h-full antialiased">
      <body className="flex min-h-full flex-col bg-gray-50 text-gray-900">
        <header className="bg-red-800 text-white">
          <div className="mx-auto max-w-5xl px-4 py-3">
            <div className="text-lg font-bold">CỔNG DỊCH VỤ CÔNG</div>
            <div className="text-xs opacity-80">Phân hệ người dân</div>
          </div>
        </header>
        <main className="mx-auto w-full max-w-5xl flex-1 px-4 py-6">{children}</main>
      </body>
    </html>
  );
}
