package ecsite.config

import spock.lang.Specification

class AppPropertiesSpec extends Specification {

    private static final String SECRET = '0123456789abcdef0123456789abcdef'

    private static Closure env(Map<String, String> values) {
        return { String name -> values[name] }
    }

    def "必須項目がそろっていれば読み込め、省略可能な項目は既定値になる"() {
        when:
        def p = AppProperties.load(env(POSTGRES_DB: 'db', POSTGRES_USER: 'u', POSTGRES_PASSWORD: 'p', JWT_SECRET: SECRET))

        then:
        p.dbHost() == 'localhost'
        p.dbPort() == '5432'
        p.staticDir() == '../frontend/dist'
        !p.cookieSecure()
        p.jdbcUrl() == 'jdbc:postgresql://localhost:5432/db?sslmode=disable'
    }

    def "COOKIE_SECURE は true（大文字小文字を問わない）のときだけ有効"() {
        expect:
        AppProperties.load(env(POSTGRES_DB: 'db', POSTGRES_USER: 'u', POSTGRES_PASSWORD: 'p', JWT_SECRET: SECRET,
                COOKIE_SECURE: value)).cookieSecure() == expected

        where:
        value   | expected
        'true'  | true
        'TRUE'  | true
        'false' | false
        ''      | false
        '1'     | false
    }

    def "必須の環境変数が無ければ、欠けた名前をすべて挙げて失敗する"() {
        when:
        AppProperties.load(env(POSTGRES_USER: 'u'))

        then:
        def e = thrown(IllegalStateException)
        e.message == 'required environment variables are not set: POSTGRES_DB, POSTGRES_PASSWORD, JWT_SECRET'
    }

    def "JWT_SECRET が32文字未満なら失敗する"() {
        when:
        AppProperties.load(env(POSTGRES_DB: 'db', POSTGRES_USER: 'u', POSTGRES_PASSWORD: 'p', JWT_SECRET: 'x' * 31))

        then:
        def e = thrown(IllegalStateException)
        e.message == 'JWT_SECRET must be at least 32 characters'
    }
}
