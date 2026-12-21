/* Trang chủ tĩnh của phân hệ người dân. */
export default function HomePage() {
  return (
    <div className="mx-auto max-w-2xl gov-sheet border-t-[3px] border-t-[#A61C1C] p-6 sm:p-8">
      <p className="text-[11px] font-semibold uppercase tracking-wider text-[#8B1515]">Cổng Dịch vụ công</p>
      <h1 className="font-official mt-1 text-2xl font-bold text-[#1C1917]">Phân hệ người dân</h1>
      <p className="mt-4 text-sm text-[#57534E]">
        Cổng dịch vụ công trực tuyến dành cho công dân. Chức năng đăng ký và đăng nhập tài khoản sẽ được bổ sung ở bản phát hành tiếp theo.
      </p>
    </div>
  );
}
