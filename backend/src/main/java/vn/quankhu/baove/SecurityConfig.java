package vn.quankhu.baove;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import vn.quankhu.baove.auth.JwtAuthFiler;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthFiler jwtAuthFiler;

    /**
     * Danh sách origins được phép, cấu hình qua biến môi trường APP_CORS_ORIGINS
     * (phân cách bởi dấu phẩy). Nếu không set, dùng fallback cho môi trường dev.
     *
     * Ví dụ: APP_CORS_ORIGINS=http://192.168.1.5,http://192.168.1.5:5173,http://localhost:5173
     */
    @Value("${app.cors.allowed-origins:http://localhost,http://localhost:80,http://localhost:5173,http://127.0.0.1,http://127.0.0.1:80,http://127.0.0.1:5173,http://192.168.1.5,http://192.168.1.5:5173,https://phanmembaovequannhan-1.onrender.com,https://phanmembaovequannhan-1.onrender.com:80,https://phanmembaovequannhan-1.onrender.com:5173,https://web-admin-plum-kappa.vercel.app,https://web-admin-plum-kappa.vercel.app:80,https://web-admin-plum-kappa.vercel.app:5173}")
    private String allowedOriginsConfig;

    public SecurityConfig(JwtAuthFiler jwtAuthFiler) {
        this.jwtAuthFiler = jwtAuthFiler;
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration cfg = new CorsConfiguration();

        // Parse danh sách origins từ cấu hình
        List<String> origins = Arrays.stream(allowedOriginsConfig.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());

        cfg.setAllowedOrigins(origins);
        cfg.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
        cfg.setAllowedHeaders(List.of("*"));
        cfg.setExposedHeaders(List.of("Authorization"));
        cfg.setAllowCredentials(true);
        cfg.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource src = new UrlBasedCorsConfigurationSource();
        src.registerCorsConfiguration("/**", cfg);
        return src;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                // Preflight luôn pass
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                // Public
                .requestMatchers(AntPathRequestMatcher.antMatcher("/api/health")).permitAll()
                .requestMatchers(AntPathRequestMatcher.antMatcher("/actuator/**")).permitAll()
                .requestMatchers(AntPathRequestMatcher.antMatcher("/api/auth/login")).permitAll()
                .requestMatchers(AntPathRequestMatcher.antMatcher("/api/auth/otp")).permitAll()
                .requestMatchers(AntPathRequestMatcher.antMatcher("/api/public/**")).permitAll()
                .requestMatchers(AntPathRequestMatcher.antMatcher("/error")).permitAll()
                .requestMatchers(AntPathRequestMatcher.antMatcher("/uploads/**")).permitAll()
                // Role-based
                .requestMatchers(AntPathRequestMatcher.antMatcher("/api/admin/**")).hasRole("QT")
                .requestMatchers(AntPathRequestMatcher.antMatcher("/api/cb2/**")).hasAnyRole("CB2", "QT")
                .requestMatchers(AntPathRequestMatcher.antMatcher("/api/cb1/**")).hasAnyRole("CB1", "CB2", "QT")
                .requestMatchers(AntPathRequestMatcher.antMatcher("/ws/**")).permitAll()
                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtAuthFiler, UsernamePasswordAuthenticationFilter.class)
            .httpBasic(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable)
            .logout(AbstractHttpConfigurer::disable);

        return http.build();
    }
}