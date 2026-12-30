/** Địa chỉ IP chỉ được ghi khi đúng dạng IPv4, IPv6. */
package vn.tthc.officer.nhatky;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

class DongNhatKyTest {

    @AfterEach
    void donDep() {
        RequestContextHolder.resetRequestAttributes();
    }

    private String ipDuocGhi(String ip) {
        var yeuCau = new MockHttpServletRequest();
        yeuCau.setAttribute(DongNhatKy.THUOC_TINH_IP, ip);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(yeuCau));
        return DongNhatKy.veHoSo(ThaoTac.APPLICATION_VIEW, null, null, null).diaChiIp();
    }

    @Test
    void keepsRealAddresses_dropsEverythingElse() {
        for (String dung : new String[] {"203.0.113.7", "2001:db8::1", "::1"}) assertThat(ipDuocGhi(dung)).isEqualTo(dung);
        for (String sai : new String[] {"999.999.999.999", "001090000001.", "1.2.3", "abc:zz", ":::::"}) {
            assertThat(ipDuocGhi(sai)).isNull();
        }
    }
}
