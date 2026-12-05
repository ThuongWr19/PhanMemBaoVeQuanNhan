package vn.quankhu.baove.auth;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import vn.quankhu.baove.officer.Officer;

@Service 
public class JwtService {
    private final String secret;
    private final long expireMinutes;

    public JwtService(
        @Value("${app.jwt.secret}") String secret,
        @Value("${app.jwt.expire-minutes}") long expireMinutes
    ) {
        this.secret = secret;
        this.expireMinutes = expireMinutes;
    }

    public String generateToken(Officer officer){
        Date now = new Date();
        Date exp = new Date(now.getTime() + expireMinutes * 60_000L);
        return Jwts.builder()
                    .subject(String.valueOf(officer.getId()))
                    .claim("username", officer.getUsername())
                    .claim("role", officer.getRole().name())
                    .claim("unitId", officer.getUnitId())
                    .claim("fullName", officer.getFullName())
                    .issuedAt(now)
                    .expiration(exp)
                    .signWith(key())
                    .compact();
    }

    public Claims parse(String token){
        return Jwts.parser().verifyWith(key()).build().parseSignedClaims(token).getPayload();
    }

    public long getExpiresInSeconds(){
        return expireMinutes * 60L;
    }

    private SecretKey key() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }
}
