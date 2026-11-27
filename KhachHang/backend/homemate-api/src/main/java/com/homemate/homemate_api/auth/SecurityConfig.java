package com.homemate.homemate_api.auth;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, AuthService authService) throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((req, res, ex) -> res.sendError(HttpServletResponse.SC_UNAUTHORIZED))
                        .accessDeniedHandler((req, res, ex) -> res.sendError(HttpServletResponse.SC_FORBIDDEN)))
                .authorizeHttpRequests(a -> a
                        .requestMatchers(HttpMethod.GET, "/api/khu-vuc", "/api/danh-muc", "/api/danh-muc/*/dich-vu",
                                "/api/dich-vu/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/yeu-cau-otp", "/api/auth/xac-minh-otp",
                                "/api/auth/dang-ky", "/api/auth/lam-moi").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/dev/otp/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/auth/me").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/auth/dang-xuat").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/don-hang").hasAuthority("KHACH")
                        .requestMatchers(HttpMethod.POST, "/api/don-hang/*/huy").hasAuthority("KHACH")
                        .requestMatchers(HttpMethod.GET, "/api/don-hang/cua-toi", "/api/don-hang/*").hasAuthority("KHACH")
                        .requestMatchers("/api/tho/**").denyAll()
                        .requestMatchers("/api/quan-tri/**").hasAuthority("QUAN_TRI")
                        .requestMatchers("/api/cskh/**").hasAnyAuthority("QUAN_TRI", "CSKH")
                        .anyRequest().denyAll())
                .addFilterBefore(new BearerAuthFilter(authService), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
