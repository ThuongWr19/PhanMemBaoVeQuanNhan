package vn.quankhu.baove.alert;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class AlertWebSocketHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(AlertWebSocketHandler.class);
    
    // Lưu trữ session theo officerId để có thể push message
    public static final Map<Long, WebSocketSession> sessions = new ConcurrentHashMap<>();

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        try {
            String token = (String) session.getAttributes().get("JWT_TOKEN");
            if (token != null) {
                Long officerId = extractOfficerId(token);
                if (officerId != null) {
                    session.getAttributes().put("OFFICER_ID", officerId);
                    sessions.put(officerId, session);
                    log.info("[WS] Officer {} connected. Total sessions: {}", officerId, sessions.size());
                } else {
                    log.warn("[WS] Invalid token, closing connection");
                    session.close(CloseStatus.NOT_ACCEPTABLE);
                }
            } else {
                session.close(CloseStatus.NOT_ACCEPTABLE);
            }
        } catch (Exception e) {
            log.error("[WS] Error establishing connection", e);
            try { session.close(CloseStatus.SERVER_ERROR); } catch (Exception ignored) {}
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        Long officerId = (Long) session.getAttributes().get("OFFICER_ID");
        if (officerId != null) {
            sessions.remove(officerId);
            log.info("[WS] Officer {} disconnected. Total sessions: {}", officerId, sessions.size());
        }
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        // App cán bộ thường chỉ nhận (subscribe), không cần gửi message lên server qua WS
    }

    /**
     * Gửi message đến một officer cụ thể (được gọi từ AlertService hoặc AlertReminderScheduler)
     */
    public void sendToOfficer(Long officerId, String message) {
        WebSocketSession session = sessions.get(officerId);
        if (session != null && session.isOpen()) {
            try {
                session.sendMessage(new TextMessage(message));
            } catch (Exception e) {
                log.error("[WS] Failed to send message to officer {}", officerId, e);
            }
        } else {
            log.debug("[WS] No active session for officer {}", officerId);
        }
    }

    /**
     * Giải mã JWT để lấy officerId (sub)
     * Đã cập nhật cú pháp cho JJWT 0.12.x
     */
    private Long extractOfficerId(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)))
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            
            String sub = claims.getSubject(); // sub là officerId trong AuthService
            return Long.parseLong(sub);
        } catch (Exception e) {
            log.error("[WS] Failed to parse JWT: {}", e.getMessage());
            return null;
        }
    }
}