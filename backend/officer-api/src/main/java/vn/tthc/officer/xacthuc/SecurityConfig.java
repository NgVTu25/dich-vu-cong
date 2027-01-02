/** Cấu hình bảo mật stateless với Bearer JWT cho phân hệ cán bộ. */
package vn.tthc.officer.xacthuc;

import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import vn.tthc.officer.config.TthcProperties;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, TthcProperties props) throws Exception {
        String[] publicPaths = props.security().publicPaths().toArray(String[]::new);
        String[] allowedRoles = props.security().allowedRoles().toArray(String[]::new);
        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(publicPaths).permitAll()
                        .requestMatchers("/api/thu-tuc/**", "/api/thong-ke/**", "/api/nhat-ky/**", "/api/tai-khoan-can-bo/**", "/api/don-vi/**").hasRole("ADMIN")
                        // ADMIN quản trị thủ tục, không mở hay xử lý dữ liệu của người dân.
                        .requestMatchers("/api/ho-so/**", "/api/tai-khoan-cong-dan/**").hasRole("OFFICER")
                        .anyRequest().hasAnyRole(allowedRoles))
                .oauth2ResourceServer(rs -> rs.jwt(j -> j.jwtAuthenticationConverter(jwtConverter())))
                // Đứng sau bước kiểm tra JWT và trước bước gán người dùng ẩn danh, nên biết request đã đăng nhập chưa.
                .addFilterBefore(new KhoaNoiBoFilter(props), AnonymousAuthenticationFilter.class)
                .build();
    }

    @Bean JwtDecoder jwtDecoder(JwtService jwtService) { return jwtService.layBoGiaiMa(); }
    @Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }

    private JwtAuthenticationConverter jwtConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            String role = jwt.getClaimAsString(JwtService.CLAIM_ROLE);
            return role == null ? List.of() : List.of(new SimpleGrantedAuthority("ROLE_" + role));
        });
        return converter;
    }
}
