/* Tra cứu thủ tục hành chính đang áp dụng (F-CIT-003). */
package vn.tthc.citizen.service;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.tthc.citizen.repo.ThuTucRepository;
import vn.tthc.citizen.web.ApiException;
import vn.tthc.citizen.web.ThuTucDtos.ProcedureDetail;
import vn.tthc.citizen.web.ThuTucDtos.ProcedureRow;

@Service
@Transactional(readOnly = true, timeout = 3)
public class ThuTucService {

    private final ThuTucRepository thuTucRepository;

    public ThuTucService(ThuTucRepository thuTucRepository) { this.thuTucRepository = thuTucRepository; }

    public List<ProcedureRow> layDanhSach() { return thuTucRepository.layDanhSachDangApDung(); }

    public ProcedureDetail layChiTiet(String maThuTuc) {
        return thuTucRepository.findByMaThuTucAndDangApDungTrue(maThuTuc)
                .map(ProcedureDetail::tuThuTuc)
                .orElseThrow(() -> ApiException.tao(HttpStatus.NOT_FOUND, "MSG-E010", "thủ tục"));
    }
}
