/* Duyệt tài khoản người dân: API-OFF-005, 006, 007, 011 (F-OFF-014). */
package vn.tthc.officer.web;

import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.context.MessageSource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.tthc.officer.domain.NguoiDungStatus;
import vn.tthc.officer.service.TaiKhoanCongDanService;
import vn.tthc.officer.web.Params.PageResult;
import vn.tthc.officer.web.TaiKhoanCongDanDtos.AccountDetail;
import vn.tthc.officer.web.TaiKhoanCongDanDtos.AccountRow;
import vn.tthc.officer.web.TaiKhoanCongDanDtos.AutoRejectAccountsResponse;
import vn.tthc.officer.web.TaiKhoanCongDanDtos.ReviewRequest;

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
        NguoiDungStatus st = Params.enumParam(status, NguoiDungStatus.PENDING, EnumSet.allOf(NguoiDungStatus.class),
                NguoiDungStatus.class, "status", "Trạng thái", fields, messages);
        int p = Params.intParam(page, 0, 0, Integer.MAX_VALUE, "page", "Trang", fields, messages);
        int s = Params.intParam(size, 20, 1, 100, "size", "Số dòng", fields, messages);
        if (!fields.isEmpty()) {
            throw ApiException.invalidFields(fields);
        }
        return accounts.list(st, p, s);
    }

    @GetMapping("/{id}")
    public AccountDetail get(@PathVariable String id) {
        return accounts.get(Params.uuid(id, "tài khoản"));
    }

    @PostMapping("/auto-reject-mismatch")
    public AutoRejectAccountsResponse autoRejectMismatch() {
        return accounts.autoRejectMismatch();
    }

    @PostMapping("/{id}/review")
    public AccountDetail review(@PathVariable String id, @RequestBody(required = false) ReviewRequest body) {
        var uuid = Params.uuid(id, "tài khoản");
        String decision = body == null ? null : body.decision();
        String note = body == null ? null : body.note();
        Map<String, String> fields = new LinkedHashMap<>();
        if (!"APPROVE".equals(decision) && !"REJECT".equals(decision)) {
            fields.put("decision", messages.getMessage("MSG-E008", new Object[] {"quyết định"}, ApiExceptionHandler.VI));
        }
        String trimmed = note == null ? "" : note.trim();
        if ("REJECT".equals(decision) && trimmed.isEmpty()) {
            fields.put("note", messages.getMessage("MSG-E001", new Object[] {"Lý do từ chối"}, ApiExceptionHandler.VI));
        } else if (trimmed.length() > 500) {
            fields.put("note", messages.getMessage("MSG-E007", new Object[] {"Lý do", 500}, ApiExceptionHandler.VI));
        }
        return accounts.review(uuid, decision, note, fields);
    }
}
