package vn.quankhu.baove.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import vn.quankhu.baove.officer.Officer;
import vn.quankhu.baove.officer.OfficerRepository;

import java.util.List;

/**
 * CHỈ CHẠY KHI app.auth.expose-otp=true (dev).
 * Tự động reset mật khẩu của tất cả officer về "Admin@12345" nếu hash không khớp.
 * PHẢI xoá file này hoặc tắt expose-otp trước production.
 */
@Configuration
@ConditionalOnProperty(name = "app.auth.expose-otp", havingValue = "true")
public class DevPasswordSeeder {

    private static final Logger log = LoggerFactory.getLogger(DevPasswordSeeder.class);
    private static final String DEV_PASSWORD = "Admin@12345";

    @Bean
    public CommandLineRunner seedDevPasswords(OfficerRepository repo) {
        return args -> {
            BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
            List<Officer> officers = repo.findAll();

            if (officers.isEmpty()) {
                log.warn("[DEV] Khong co officer nao trong DB. Kiem tra Flyway V1.");
                return;
            }

            // Sinh 1 hash mới cho "Admin@12345" (salt ngẫu nhiên mỗi lần)
            String freshHash = encoder.encode(DEV_PASSWORD);

            for (Officer o : officers) {
                boolean matched = encoder.matches(DEV_PASSWORD, o.getPasswordHash());
                log.info("[DEV] User '{}' - hash hien tai khop '{}': {}",
                        o.getUsername(), DEV_PASSWORD, matched);

                if (!matched) {
                    o.setPasswordHash(freshHash);
                    o.setFailedLoginCount(0);
                    o.setLockedUntil(null);
                    repo.save(o);
                    log.warn("[DEV] Reset mat khau '{}' -> '{}'",
                            o.getUsername(), DEV_PASSWORD);
                }
            }

            log.info("[DEV] Hoan tat kiem tra {} officer(s). Mat khau dev: {}",
                    officers.size(), DEV_PASSWORD);
        };
    }
}