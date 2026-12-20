package ecsite.auth

import java.nio.charset.StandardCharsets
import java.time.Duration
import java.time.Instant
import java.util.Date

import io.jsonwebtoken.JwtException
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Keys
import spock.lang.Specification

class JwtServiceSpec extends Specification {

    private static final String SECRET = '0123456789abcdef0123456789abcdef'

    def jwt = new JwtService(SECRET, JwtService.TOKEN_TTL)

    def "発行したトークンを検証でき、有効期限は約24時間後"() {
        when:
        def issued = jwt.issue(42, Instant.now())

        then:
        jwt.parse(issued.token()) == 42
        def remaining = Duration.between(Instant.now(), issued.expiresAt())
        remaining > Duration.ofHours(23) && remaining < Duration.ofHours(25)
    }

    def "期限切れのトークンは拒否する"() {
        given:
        def expired = jwt.issue(1, Instant.now().minus(Duration.ofHours(25))).token()

        when:
        jwt.parse(expired)

        then:
        thrown(JwtException)
    }

    def "別の鍵で署名したトークンは拒否する"() {
        given:
        def other = new JwtService('ffffffffffffffffffffffffffffffff', JwtService.TOKEN_TTL).issue(1, Instant.now()).token()

        when:
        jwt.parse(other)

        then:
        thrown(JwtException)
    }

    def "JWT ではない文字列は拒否する"() {
        when:
        jwt.parse('not-a-jwt')

        then:
        thrown(JwtException)
    }

    def "HS256 以外のアルゴリズムで署名したトークンは拒否する"() {
        given: '鍵が十分長ければ HS384 でも署名できるが、Go 版と同じく HS256 のみ許可する'
        def longSecret = 'a' * 64
        def key = Keys.hmacShaKeyFor(longSecret.getBytes(StandardCharsets.UTF_8))
        def token = Jwts.builder().subject('1').expiration(Date.from(Instant.now().plusSeconds(60)))
                .signWith(key, Jwts.SIG.HS384).compact()

        when:
        new JwtService(longSecret, JwtService.TOKEN_TTL).parse(token)

        then:
        thrown(JwtException)
    }

    def "有効期限の無いトークンは拒否する"() {
        given:
        def key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8))
        def token = Jwts.builder().subject('1').signWith(key, Jwts.SIG.HS256).compact()

        when:
        jwt.parse(token)

        then:
        thrown(JwtException)
    }

    def "sub が数値でない・0以下のトークンは拒否する"() {
        given:
        def key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8))
        def token = Jwts.builder().subject(subject).expiration(Date.from(Instant.now().plusSeconds(60)))
                .signWith(key, Jwts.SIG.HS256).compact()

        when:
        jwt.parse(token)

        then:
        thrown(JwtException)

        where:
        subject << ['abc', '0', '-5']
    }
}
