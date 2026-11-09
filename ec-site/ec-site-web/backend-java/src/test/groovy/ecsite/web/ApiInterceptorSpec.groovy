package ecsite.web

import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse

import com.fasterxml.jackson.databind.ObjectMapper

import ecsite.apperr.ApiException
import ecsite.auth.JwtService
import ecsite.model.User
import ecsite.service.UserFinder
import jakarta.servlet.http.Cookie
import spock.lang.Specification

class ApiInterceptorSpec extends Specification {

    static final String SECRET = '0123456789abcdef0123456789abcdef'

    def jwt = new JwtService(SECRET, JwtService.TOKEN_TTL)
    // モックライブラリは使わず、Groovy のマップをインターフェースに変換したスタブで呼び出しを記録する
    List<Long> lookups = []
    Closure<User> onFind = { long id -> null }
    def users = [findById: { long id -> lookups << id; onFind(id) }] as UserFinder
    def interceptor = new ApiInterceptor(jwt, users, new ObjectMapper())
    def response = new MockHttpServletResponse()

    private static MockHttpServletRequest request(String method, String header = null) {
        def r = new MockHttpServletRequest(method, '/api/x')
        if (header != null) {
            r.addHeader('X-Requested-With', header)
        }
        return r
    }

    def "状態を変えるリクエストは X-Requested-With: XMLHttpRequest が無いと 403"() {
        when:
        def proceed = interceptor.preHandle(request(method, header), response, new Object())

        then:
        proceed == expectedProceed
        response.status == (expectedProceed ? 200 : 403)

        where:
        method   | header           | expectedProceed
        'GET'    | null             | true
        'POST'   | null             | false
        'PATCH'  | null             | false
        'DELETE' | 'fetch'          | false
        'POST'   | 'XMLHttpRequest' | true
        'DELETE' | 'XMLHttpRequest' | true
    }

    def "403 の本文は共通のエラー形式"() {
        when:
        interceptor.preHandle(request('POST'), response, new Object())

        then:
        response.contentType.startsWith('application/json')
        response.contentAsString == '{"code":"FORBIDDEN","message":"リクエストが不正です"}'
    }

    def "HEAD と OPTIONS は未定義ルートとして 404"() {
        when:
        def proceed = interceptor.preHandle(request(method), response, new Object())

        then:
        !proceed
        response.status == 404

        where:
        method << ['HEAD', 'OPTIONS']
    }

    def "有効な JWT Cookie があれば現在のユーザーを設定する"() {
        given:
        def user = new User(id: 7L, name: 'n')
        onFind = { long id -> user }
        def req = request('GET')
        req.setCookies(new Cookie(JwtService.COOKIE_NAME, jwt.issue(7, java.time.Instant.now()).token()))

        when:
        def proceed = interceptor.preHandle(req, response, new Object())

        then:
        lookups == [7L]
        proceed
        Requests.currentUser(req).is(user)
    }

    def "不正な JWT は 401 にせず未ログイン扱いにする"() {
        given:
        def req = request('GET')
        req.setCookies(new Cookie(JwtService.COOKIE_NAME, 'garbage'))

        when:
        def proceed = interceptor.preHandle(req, response, new Object())

        then:
        lookups.isEmpty()
        proceed
        Requests.currentUser(req) == null
    }

    def "JWT が有効でもユーザーが存在しなければ未ログイン扱い"() {
        given:
        def req = request('GET')
        req.setCookies(new Cookie(JwtService.COOKIE_NAME, jwt.issue(7, java.time.Instant.now()).token()))

        when:
        def proceed = interceptor.preHandle(req, response, new Object())

        then:
        lookups == [7L]
        proceed
        Requests.currentUser(req) == null
    }

    def "ユーザー取得で DB エラーなら 500"() {
        given:
        onFind = { long id -> throw new IllegalStateException('db down') }
        def req = request('GET')
        req.setCookies(new Cookie(JwtService.COOKIE_NAME, jwt.issue(7, java.time.Instant.now()).token()))

        when:
        def proceed = interceptor.preHandle(req, response, new Object())

        then:
        lookups == [7L]
        !proceed
        response.status == 500
        response.contentAsString.contains('INTERNAL_ERROR')
    }

    def "CSRF の検査は JWT の読み込みより先に行う"() {
        given:
        def req = request('POST')
        req.setCookies(new Cookie(JwtService.COOKIE_NAME, jwt.issue(7, java.time.Instant.now()).token()))

        when:
        def proceed = interceptor.preHandle(req, response, new Object())

        then:
        lookups.isEmpty()
        !proceed
        response.status == 403
    }

    def "未ログインで要ログインの API を呼ぶと 401"() {
        when:
        Requests.requireUser(request('GET'))

        then:
        def e = thrown(ApiException)
        e.status() == 401
        e.code() == 'UNAUTHORIZED'
    }
}
