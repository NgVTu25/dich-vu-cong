/* Danh mục thủ tục (công khai, không cần đăng nhập). */
package vn.tthc.citizen.web;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.citizen.domain.ThuTuc;
import vn.tthc.citizen.repo.ThuTucRepository;

@RestController
@RequestMapping("/api/procedures")
public class ThuTucController {

    private final ThuTucRepository procedures;
    private final ObjectMapper mapper;

    public ThuTucController(ThuTucRepository procedures, ObjectMapper mapper) {
        this.procedures = procedures;
        this.mapper = mapper;
    }

    @GetMapping
    public List<ThuTucDto> list() {
        return procedures.findByActiveTrueOrderByNameAsc().stream()
                .map(p -> ThuTucDto.summary(p, mapper)).toList();
    }

    @GetMapping("/{code}")
    public ThuTucDto get(@PathVariable String code) {
        return procedures.findByCode(code)
                .filter(ThuTuc::isActive)
                .map(p -> ThuTucDto.full(p, mapper))
                .orElseThrow(() -> ApiException.notFound("Không tìm thấy thủ tục " + code));
    }
}
