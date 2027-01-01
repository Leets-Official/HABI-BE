package com.leets8th.habi.global.config;

import com.leets8th.habi.domain.auth.service.AuthCookies;
import com.leets8th.habi.domain.auth.service.SessionService;
import com.leets8th.habi.global.security.SecurityErrorHandler;
import com.leets8th.habi.global.security.SessionAuthenticationFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final String[] PUBLIC_URLS = {
            "/health",
            "/swagger-ui/**",
            "/v3/api-docs/**",
            "/api/auth/**",
            "/api/config",
            "/api/products",
            "/api/products/*/state",
            "/api/dev/**" // 개발용 로그인. local 프로필이 아니면 컨트롤러가 없어 404
    };

    private static final List<String> ALLOWED_ORIGINS = List.of(
            "http://localhost:5173"
    );

    @Bean
    public SecurityFilterChain filterChain(
            HttpSecurity http, SessionService sessionService, AuthCookies authCookies) throws Exception {
        SecurityErrorHandler errorHandler = new SecurityErrorHandler();
        http
                .cors(Customizer.withDefaults())
                // 로그인 쿠키가 SameSite=Lax이고, 허용하지 않은 Origin의 요청은 CORS 설정이 403으로 막음
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(new SessionAuthenticationFilter(sessionService, authCookies),
                        UsernamePasswordAuthenticationFilter.class)
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint(errorHandler)
                        .accessDeniedHandler(errorHandler))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(PUBLIC_URLS).permitAll()
                        .anyRequest().authenticated()
                );
        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(ALLOWED_ORIGINS);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
