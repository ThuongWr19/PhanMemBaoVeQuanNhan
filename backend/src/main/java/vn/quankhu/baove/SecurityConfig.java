package vn.quankhu.baove;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;

import vn.quankhu.baove.auth.JwtAuthFiler;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthFiler jwtAuthFiler;

    public SecurityConfig(JwtAuthFiler jwtAuthFiler){
        this.jwtAuthFiler = jwtAuthFiler;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                //Public
                .requestMatchers(AntPathRequestMatcher.antMatcher("/api/health")).permitAll()
                .requestMatchers(AntPathRequestMatcher.antMatcher("/actuator/**")).permitAll()
                .requestMatchers(AntPathRequestMatcher.antMatcher("/api/auth/login")).permitAll()
                .requestMatchers(AntPathRequestMatcher.antMatcher("/api/auth/otp")).permitAll()
                .requestMatchers(AntPathRequestMatcher.antMatcher("/error")).permitAll()
                .requestMatchers(AntPathRequestMatcher.antMatcher("/api/public/**")).permitAll()

                //Role-based
                .requestMatchers(AntPathRequestMatcher.antMatcher("/api/admin/**")).hasRole("QT")
                .requestMatchers(AntPathRequestMatcher.antMatcher("/api/cb2/**")).hasAnyRole("CB2", "QT")
                .requestMatchers(AntPathRequestMatcher.antMatcher("/api/cb1/**")).hasAnyRole("CB1", "CB2", "QT")

                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtAuthFiler, UsernamePasswordAuthenticationFilter.class)
            .httpBasic(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable)
            .logout(AbstractHttpConfigurer::disable);
        return http.build();
    }
}