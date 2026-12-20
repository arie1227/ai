package ecsite.auth;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import ecsite.config.AppProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/** HS256 の JWT を発行・検証する。 */
@Component
public class JwtService {

    public static final String COOKIE_NAME = "ec-site_token";
    public static final Duration TOKEN_TTL = Duration.ofHours(24);

    public record Issued(String token, Instant expiresAt) {
    }

    private final SecretKey key;
    private final Duration ttl;

    @Autowired
    public JwtService(AppProperties props) {
        this(props.jwtSecret(), TOKEN_TTL);
    }

    /** テスト用に有効期間を指定できるコンストラクタ。 */
    public JwtService(String secret, Duration ttl) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.ttl = ttl;
    }

    public Issued issue(long userId, Instant now) {
        Instant exp = now.plus(ttl);
        String token = Jwts.builder()
                .subject(Long.toString(userId))
                .issuedAt(Date.from(now))
                .expiration(Date.from(exp))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
        return new Issued(token, exp);
    }

    /** 署名・期限を検証して sub のユーザー ID を返す。不正なら JwtException。 */
    public long parse(String token) {
        Jws<Claims> jws = Jwts.parser().verifyWith(key).build().parseSignedClaims(token);
        // HS384 / HS512 は受け付けない（Go 版は HS256 のみ許可）
        if (!"HS256".equals(jws.getHeader().getAlgorithm())) {
            throw new JwtException("unexpected algorithm");
        }
        Claims claims = jws.getPayload();
        if (claims.getExpiration() == null) {
            throw new JwtException("exp is required");
        }
        try {
            long id = Long.parseLong(claims.getSubject());
            if (id <= 0) {
                throw new JwtException("invalid subject");
            }
            return id;
        } catch (NumberFormatException e) {
            throw new JwtException("invalid subject");
        }
    }
}
