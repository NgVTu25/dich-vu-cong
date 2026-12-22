/** API duyệt tài khoản người dân: API-OFF-005, 006 (F-OFF-014). */
package vn.tthc.officer.web;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.context.MessageSource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.tthc.officer.domain.NguoiDungStatus;
import vn.tthc.officer.service.TaiKhoanCongDanService;
import vn.tthc.officer.web.TaiKhoanCongDanDtos.AccountDetail;
import vn.tthc.officer.web.TaiKhoanCongDanDtos.AccountRow;

@RestController
@RequestMapping("/api/citizen-accounts")
public class TaiKhoanCongDanController {

    private final TaiKhoanCongDanService accounts;
    private final MessageSource messages;

    public TaiKhoanCongDanController(TaiKhoanCongDanService accounts, MessageSource messages) {
        this.accounts = accounts;
        this.messages = messages;
    }

    @GetMapping
    public PageResult<AccountRow> list(@RequestParam(required = false) String status,
                                       @RequestParam(required = false) String page,
                                       @RequestParam(required = false) String size) {
        Map<String, String> fields = new LinkedHashMap<>();
        NguoiDungStatus st = Params.enumParam(status, NguoiDungStatus.PENDING, NguoiDungStatus.class,
                "status", "Trạng thái", fields, messages);
        int p = Params.intParam(page, 0, 0, Integer.MAX_VALUE, "page", "Trang", fields, messages);
        int s = Params.intParam(size, 20, 1, 100, "size", "Số dòng", fields, messages);
        if (!fields.isEmpty()) {
            throw ApiException.duLieuKhongHopLe(fields);
        }
        return accounts.list(st, p, s);
    }

    @GetMapping("/{id}")
    public AccountDetail get(@PathVariable String id) {
        return accounts.get(Params.uuid(id, "tài khoản"));
    }
}
