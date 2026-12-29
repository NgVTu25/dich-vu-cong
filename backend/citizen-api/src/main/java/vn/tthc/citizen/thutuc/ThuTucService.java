/* Tra cứu thủ tục hành chính đang áp dụng (F-CIT-003). */
package vn.tthc.citizen.thutuc;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.tthc.citizen.common.ApiException;
import vn.tthc.citizen.thutuc.ThuTucDtos.ThuTucChiTiet;
import vn.tthc.citizen.thutuc.ThuTucDtos.ThuTucTomTat;

@Service
@Transactional(readOnly = true, timeout = 3)
public class ThuTucService {

    private final ThuTucRepository thuTucRepository;

    public ThuTucService(ThuTucRepository thuTucRepository) { this.thuTucRepository = thuTucRepository; }

    public List<ThuTucTomTat> layDanhSach() { return thuTucRepository.layDanhSachDangApDung(); }

    public ThuTucChiTiet layChiTiet(String maThuTuc) {
        return thuTucRepository.findByMaThuTucAndDangApDungTrue(maThuTuc)
                .map(ThuTucChiTiet::tao)
                .orElseThrow(() -> ApiException.tao(HttpStatus.NOT_FOUND, "MSG-E010", "thủ tục"));
    }
}
