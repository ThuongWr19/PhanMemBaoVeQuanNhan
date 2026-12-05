package vn.quankhu.baove.alert;

import io.jsonwebtoken.Claims;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import vn.quankhu.baove.auth.JwtService;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class AlertWebSocketHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(AlertWebSocketHandler.class);

    private final JwtService jwtService;
    private final Map<Long, WebSocketSession> sessions = new ConcurrentHashMap<>();

    public AlertWebSocketHandler(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        String query = session.getUri() != null ? session.getUri().getQuery() : null;
        String token = extractQueryParam(query, "token");
        if (token == null) {
            session.close(CloseStatus.NOT_ACCEPTABLE.withReason("Missing token"));
            return;
        }
        try {
            Claims claims = jwtService.parse(token);
            Long officerId = Long.parseLong(claims.getSubject());
            sessions.put(officerId, session);
            log.info("[WS] officer {} connected (total={})", officerId, sessions.size());
        } catch (Exception e) {
            session.close(CloseStatus.NOT_ACCEPTABLE.withReason("Invalid token"));
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessions.entrySet().removeIf(e -> e.getValue().equals(session));
        log.info("[WS] closed, remaining={}", sessions.size());
    }

    public void sendToOfficer(Long officerId, String json) {
        WebSocketSession s = sessions.get(officerId);
        if (s != null && s.isOpen()) {
            try {
                s.sendMessage(new TextMessage(json));
            } catch (Exception ex) {
                log.warn("[WS] send fail: {}", ex.getMessage());
            }
        }
    }

    private String extractQueryParam(String query, String key) {
        if (query == null) return null;
        for (String kv : query.split("&")) {
            int i = kv.indexOf('=');
            if (i > 0 && kv.substring(0, i).equals(key)) return kv.substring(i + 1);
        }
        return null;
    }
}