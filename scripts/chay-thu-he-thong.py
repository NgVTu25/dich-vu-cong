"""Chạy thử toàn bộ luồng trên hệ thống thật ở máy cục bộ (web 3000, 3001) với CSDL vừa migrate, chưa có hồ sơ.

Cách chạy, từ thư mục gốc của repo:  python scripts/chay-thu-he-thong.py
Chỉ dùng tài khoản mẫu của migration V2 và cư dân mẫu của V4, không chạy trên môi trường thật.
"""
import json, re, sys, uuid, urllib.request, urllib.error, http.cookiejar, datetime, io
ROOT = sys.argv[1] if len(sys.argv) > 1 else '.'
mau = io.open(ROOT + '/backend/citizen-api/src/test/java/vn/tthc/citizen/test/ToKhaiMau.java', encoding='utf-8').read()
def to_khai(ma):
    lit = re.search(r'case "%s" -> ("(?:\\.|[^"\\])*");' % ma, mau).group(1)
    return json.loads(json.loads(lit).replace('%NGAY%', str(datetime.date.today() + datetime.timedelta(30))))

class Web:
    def __init__(s, port):
        s.base = 'http://localhost:%d' % port
        s.op = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))
    def call(s, method, path, body=None, raw=None, ctype='application/json'):
        data = raw if raw is not None else (None if body is None else json.dumps(body).encode())
        rq = urllib.request.Request(s.base + path, data=data, method=method, headers={'Origin': s.base, 'Content-Type': ctype})
        try:
            with s.op.open(rq, timeout=120) as r: st, b = r.status, r.read()
        except urllib.error.HTTPError as e: st, b = e.code, e.read()
        try: return st, json.loads(b)
        except Exception: return st, b
    def up(s, hs, ma, name, content):
        bd = uuid.uuid4().hex
        raw = (('--%s\r\nContent-Disposition: form-data; name="maGiayTo"\r\n\r\n%s\r\n--%s\r\nContent-Disposition: form-data; name="tep"; filename="%s"\r\nContent-Type: application/pdf\r\n\r\n') % (bd, ma, bd, name)).encode() + content + ('\r\n--%s--\r\n' % bd).encode()
        return s.call('POST', '/api/ho-so/%s/tep' % hs, raw=raw, ctype='multipart/form-data; boundary=' + bd)

bad = 0
def check(label, got, want):
    global bad
    st, body = got
    ok = st == want
    bad += not ok
    print('%s %-52s %s' % ('OK  ' if ok else 'FAIL', label, st), '' if ok else str(body)[:400])
    return body

PDF = b'%PDF-1.4\n%demo\n'
CCCD, MK = '001192000002', 'Congdan@123'
nd, cb, qt = Web(3000), Web(3001), Web(3001)
dk = dict(hoTen='Nguyễn Thị Hoa', soCccd=CCCD, soDienThoai='0912345603', email='hoa.demo@example.vn', matKhau=MK,
          maTinh=1, tenTinh='Thành phố Hà Nội', maXa=4, tenXa='Phường Ba Đình', diaChiChiTiet='Số 12 ngõ 5 phố Đội Cấn')
check('1 đăng ký', nd.call('POST', '/api/xac-thuc/dang-ky', dk), 201)
check('  chưa duyệt thì không đăng nhập được', nd.call('POST', '/api/xac-thuc/dang-nhap', dict(tenDangNhap=CCCD, matKhau=MK)), 403)
check('2 cán bộ đăng nhập', cb.call('POST', '/api/xac-thuc/dang-nhap', dict(tenDangNhap='canbo1', matKhau='Canbo@123')), 200)
ds = check('  danh sách chờ duyệt', cb.call('GET', '/api/tai-khoan-cong-dan?trangThai=PENDING'), 200)
tk = [x for x in ds['danhSach'] if x.get('hoTen') == 'Nguyễn Thị Hoa'][0]['id']
check('  xem đối chiếu tài khoản', cb.call('GET', '/api/tai-khoan-cong-dan/' + tk), 200)
check('  duyệt', cb.call('POST', '/api/tai-khoan-cong-dan/%s/xet-duyet' % tk, dict(quyetDinh='APPROVE')), 200)
check('3 công dân đăng nhập', nd.call('POST', '/api/xac-thuc/dang-nhap', dict(tenDangNhap=CCCD, matKhau=MK)), 200)
check('  điền sẵn', nd.call('GET', '/api/du-lieu-dan-cu/toi/dien-san?maThuTuc=TAM_TRU'), 200)
tt = check('  xem thủ tục', nd.call('GET', '/api/thu-tuc/TAM_TRU'), 200)
tokhai = json.loads(json.dumps(to_khai('TAM_TRU'), ensure_ascii=False).replace('001090000001', CCCD))
tokhai['sdtLienHe'] = '0900000000'  # sửa SĐT liên hệ trên tờ khai, vẫn phải duyệt được
hs = check('4 lưu nháp', nd.call('POST', '/api/ho-so', dict(maThuTuc='TAM_TRU', duLieuToKhai=tokhai)), 201)['id']
check('  nộp khi thiếu giấy tờ', nd.call('POST', '/api/ho-so/%s/nop' % hs), 400)
check('  tệp sai định dạng', nd.up(hs, tt['giayToYeuCau'][0]['maGiayTo'] if 'maGiayTo' in tt['giayToYeuCau'][0] else tt['giayToYeuCau'][0]['ma'], 'a.pdf', b'MZ khong phai pdf'), 400)
for g in tt['giayToYeuCau']:
    if g.get('batBuoc'):
        ma = g.get('maGiayTo') or g.get('ma') or g.get('code')
        check('  đính kèm ' + ma, nd.up(hs, ma, ma + '.pdf', PDF), 201)
ma = tt['giayToYeuCau'][0].get('maGiayTo') or tt['giayToYeuCau'][0].get('ma') or tt['giayToYeuCau'][0].get('code')
check('  tệp vượt 10 MB', nd.up(hs, ma, 'to.pdf', PDF + b'0' * (10 * 1024 * 1024)), 400)
ct = nd.call('GET', '/api/ho-so/' + hs)[1]['tepDinhKem']
them = 5 - len([x for x in ct if x['maGiayTo'] == ma])
TO = PDF + b'x' * (2 * 1024 * 1024)
for i in range(them):
    tep = check('  tệp thứ %d' % (6 - them + i), nd.up(hs, ma, 'them%d.pdf' % i, TO), 201)
check('  tệp thứ 6 bị từ chối', nd.up(hs, ma, 'sau.pdf', PDF), 400)
def giong(label, web):
    st, body = web.call('GET', '/api/ho-so/%s/tep/%s' % (hs, tep['id']))
    check(label, (st if body == TO else 'sai nội dung %s' % len(body), ''), 200)
giong('  công dân tải tệp 2 MB về, đúng từng byte', nd)
check('  nộp', nd.call('POST', '/api/ho-so/%s/nop' % hs), 200)
check('5 tìm theo CCCD (POST)', cb.call('POST', '/api/ho-so/tim-kiem', dict(tuKhoa=CCCD)), 200)
check('  xem chi tiết', cb.call('GET', '/api/ho-so/' + hs), 200)
check('  đối chiếu dân cư', cb.call('GET', '/api/ho-so/%s/doi-chieu' % hs), 200)
giong('  cán bộ tải tệp 2 MB về, đúng từng byte', cb)
check('  tiếp nhận', cb.call('POST', '/api/ho-so/%s/tiep-nhan' % hs), 200)
check('  yêu cầu bổ sung', cb.call('POST', '/api/ho-so/%s/quyet-dinh' % hs, dict(quyetDinh='REQUEST_SUPPLEMENT', ghiChu='Bổ sung giấy tờ chỗ ở')), 200)
check('6 nộp bổ sung', nd.call('POST', '/api/ho-so/%s/nop-bo-sung' % hs, dict(ghiChu='Đã bổ sung')), 200)
check('7 tiếp nhận lại', cb.call('POST', '/api/ho-so/%s/tiep-nhan' % hs), 200)
check('  phê duyệt', cb.call('POST', '/api/ho-so/%s/quyet-dinh' % hs, dict(quyetDinh='APPROVE')), 200)
r = check('8 công dân xem kết quả', nd.call('GET', '/api/ho-so/' + hs), 200)
print('     trạng thái', r.get('trangThai'), 'mã', r.get('maHoSo'), 'hạn', r.get('hanGiaiQuyet'))
HAN = str(datetime.date.today() + datetime.timedelta(30))

def nop_danh_sach(ten_dai_dien):
    tk = json.loads(json.dumps(tokhai))
    for k in ('soDinhDanh', 'hoTen', 'ngaySinh', 'gioiTinh', 'sdtLienHe', 'doiTuongKhai'):
        tk.pop(k, None)
    tk.update(truongHop='THEO_DANH_SACH', hoTenDaiDien=ten_dai_dien, soDdcnDaiDien=CCCD, ngaySinhDaiDien='1992-03-10',
              gioiTinhDaiDien='NU', noiOHienTaiDaiDien='Số 12 ngõ 5', yKienNguoiDaiDien='Đề nghị đăng ký',
              tinhTamTruDs=1, xaTamTruDs=4, diaChiTamTruDs='Số 12 ngõ 5 phố Đội Cấn', noiDungDeNghiDs='Đăng ký tạm trú',
              thoiHanTamTruDs=HAN,
              danhSachCongDanTamTru=[dict(hoTen='Nguyễn Văn An', ngaySinh='1990-05-20', gioiTinh='NAM', soDdcn='001090000001',
                                          thoiHanDeNghi=HAN)])
    ho_so = check('  lưu nháp danh sách, đại diện ' + ten_dai_dien, nd.call('POST', '/api/ho-so', dict(maThuTuc='TAM_TRU', duLieuToKhai=tk)), 201)['id']
    for g in tt['giayToYeuCau']:
        if g.get('batBuoc'):
            m = g.get('maGiayTo') or g.get('ma') or g.get('code')
            check('    đính kèm ' + m, nd.up(ho_so, m, m + '.pdf', PDF), 201)
    check('    nộp', nd.call('POST', '/api/ho-so/%s/nop' % ho_so), 200)
    check('    tiếp nhận', cb.call('POST', '/api/ho-so/%s/tiep-nhan' % ho_so), 200)
    return ho_so

h1 = nop_danh_sach('Nguyễn Thị Hoa')
check('  duyệt: đại diện khớp dân cư', cb.call('POST', '/api/ho-so/%s/quyet-dinh' % h1, dict(quyetDinh='APPROVE')), 200)
h2 = nop_danh_sach('Người Khác')
check('  không duyệt: đại diện sai họ tên', cb.call('POST', '/api/ho-so/%s/quyet-dinh' % h2, dict(quyetDinh='APPROVE')), 400)
check('9 sửa liên hệ', nd.call('PUT', '/api/xac-thuc/toi', dict(email='hoa.moi@example.vn', soDienThoai='0912345603')), 200)
check('  đổi mật khẩu', nd.call('PUT', '/api/xac-thuc/toi/mat-khau', dict(matKhauHienTai=MK, matKhauMoi='Congdan@456')), 204)
check('  đăng nhập mật khẩu mới', Web(3000).call('POST', '/api/xac-thuc/dang-nhap', dict(tenDangNhap=CCCD, matKhau='Congdan@456')), 200)
check('10 admin đăng nhập', qt.call('POST', '/api/xac-thuc/dang-nhap', dict(tenDangNhap='admin', matKhau='Admin@123')), 200)
check('  tạo cán bộ', qt.call('POST', '/api/tai-khoan-can-bo', dict(tenDangNhap='canbo.demo', hoTen='Cán bộ Demo', email='canbo.demo@example.vn', soDienThoai='0911000111', donVi='Công an phường Ba Đình', matKhau='Canbo@456')), 204)
check('  danh sách cán bộ', qt.call('GET', '/api/tai-khoan-can-bo'), 200)
check('  biểu mẫu', qt.call('GET', '/api/thu-tuc'), 200)
check('  thống kê', qt.call('GET', '/api/thong-ke/ho-so'), 200)
check('  nhật ký', qt.call('GET', '/api/nhat-ky'), 200)
x = Web(3001)
for i in range(5): x.call('POST', '/api/xac-thuc/dang-nhap', dict(tenDangNhap='canbo.demo', matKhau='Sai@12345'))
check('11 sai 5 lần thì khóa', x.call('POST', '/api/xac-thuc/dang-nhap', dict(tenDangNhap='canbo.demo', matKhau='Canbo@456')), 429)
print('FAILED', bad)
sys.exit(1 if bad else 0)
