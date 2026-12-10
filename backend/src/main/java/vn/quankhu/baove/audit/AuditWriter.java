package vn.quankhu.baove.audit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import vn.quankhu.baove.officer.Officer;
import vn.quankhu.baove.officer.OfficerRepository;
import vn.quankhu.baove.officer.UserRole;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@Component
public class AuditWriter {
    private static final Logger log = LoggerFactory.getLogger(AuditWriter.class);

    private final AuditLogRepository repo;
    private final OfficerRepository officerRepo;

    public AuditWriter(AuditLogRepository repo, OfficerRepository officerRepo) {
        this.repo = repo;
        this.officerRepo = officerRepo;
    }

    /**
     * REQUIRES_NEW: Bắt buộc mở transaction riêng.
     * Nếu nghiệp vụ bên ngoài rollback, bản ghi audit này vẫn được commit.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void write(Long actorId, String action, String targetType, Long targetId, String detailJson) {
        try {
            UserRole role = null;
            if (actorId != null) {
                role = officerRepo.findById(actorId).map(Officer::getRole).orElse(null);
            }
            
            String ip = null;
            String ua = null;
            try {
                ServletRequestAttributes attrs =
                        (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
                if (attrs != null && attrs.getRequest() != null) {
                    ip = attrs.getRequest().getRemoteAddr();
                    ua = attrs.getRequest().getHeader("User-Agent");
                    if (ua != null && ua.length() > 500) ua = ua.substring(0, 500);
                }
            } catch (Exception ignored) {
                // Bỏ qua nếu gọi từ job nền (không có HTTP Request Context)
            }

            // Lấy dòng cuối cùng để nối chuỗi băm (blockchain-style)
            AuditLog prev = repo.findTopByOrderByIdDesc().orElse(null);

            AuditLog a = new AuditLog();
            a.setActorId(actorId);
            a.setActorRole(role);
            a.setAction(action);
            a.setTargetType(targetType);
            a.setTargetId(targetId);
            a.setDetailJson(detailJson);
            a.setIpAddress(ip);
            a.setUserAgent(ua);
            a.setPrevHash(prev == null ? genesis() : sha256(canonical(prev)));
            
            repo.save(a);
        } catch (Exception e) {
            // Không ném exception ra ngoài để tránh làm hỏng nghiệp vụ chính
            log.error("[AUDIT] Ghi nhật ký thất bại action={} target={}/{}: {}",
                    action, targetType, targetId, e.getMessage(), e);
        }
    }

    // ==================== CHUỖI BĂM CHỐNG SỬA ĐỔI ====================

    private static String canonical(AuditLog a) {
        return String.join("|",
                nz(a.getId()), nz(a.getActorId()), nz(a.getAction()),
                nz(a.getTargetType()), nz(a.getTargetId()), nz(a.getDetailJson()),
                nz(a.getIpAddress()), nz(a.getUserAgent()),
                a.getCreatedAt() == null ? "" : a.getCreatedAt().toString(),
                nz(a.getPrevHash()));
    }

    private static String nz(Object v) {
        return v == null ? "" : String.valueOf(v);
    }

    private static String genesis() {
        return sha256("BAOVE_AUDIT_GENESIS_V1");
    }

    private static String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("Không tính được SHA-256", e);
        }
    }
}