package ecsite.web

import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant

import org.springframework.http.MediaType
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders as R
import org.springframework.test.web.servlet.setup.MockMvcBuilders

import com.fasterxml.jackson.databind.ObjectMapper

import ecsite.auth.JwtService
import ecsite.auth.Passwords
import ecsite.config.AppProperties
import ecsite.mapper.AddressMapper
import ecsite.mapper.CartMapper
import ecsite.mapper.OrderMapper
import ecsite.mapper.ProductMapper
import ecsite.mapper.UserMapper
import ecsite.model.Product
import ecsite.model.User
import ecsite.service.CartService
import ecsite.service.OrderService
import ecsite.service.ProductService
import ecsite.service.UserService
import jakarta.servlet.http.Cookie
import spock.lang.Specification
import spock.lang.TempDir

/**
 * DB なしで、Spring MVC のルーティング・エラー形式・Cookie が Go 版の契約どおりかを確認する。
 * マッパーは Groovy のマップをインターフェースに変換したスタブ（モックライブラリは使わない）。
 */
class ApiRoutingSpec extends Specification {

    static final String SECRET = '0123456789abcdef0123456789abcdef'
    static final ObjectMapper JSON = new ObjectMapper()

    @TempDir
    Path staticDir

    def passwords = new Passwords(new BCryptPasswordEncoder(4))
    def jwt = new JwtService(SECRET, JwtService.TOKEN_TTL)

    // 各テストで差し替えるスタブの動作
    Map userStub = [:]
    Map productStub = [:]
    Map cartStub = [:]

    private MockMvc mvc() {
        def props = new AppProperties('localhost', '5432', 'db', 'u', 'p', SECRET, false, staticDir.toString())
        def users = new UserService(userStub as UserMapper, cartStub as CartMapper, passwords)
        def products = new ProductService(productStub as ProductMapper)
        def carts = new CartService(cartStub as CartMapper)
        def orders = new OrderService(cartStub as CartMapper, productStub as ProductMapper, [:] as AddressMapper, [:] as OrderMapper)
        def interceptor = new ApiInterceptor(jwt, users, JSON)
        return MockMvcBuilders.standaloneSetup(
                new AuthController(props, jwt, users, JSON),
                new ProductController(products),
                new CartController(carts, products, JSON),
                new OrderController(orders, JSON),
                new FallbackController(props))
                .setControllerAdvice(new GlobalExceptionHandler())
                .addMappedInterceptors(['/api/**'] as String[], interceptor)
                .build()
    }

    private static final Closure XHR = { it.header('X-Requested-With', 'XMLHttpRequest') }

    private static String json(Map m) { JSON.writeValueAsString(m) }

    private Cookie loginCookie(long userId = 7) {
        new Cookie(JwtService.COOKIE_NAME, jwt.issue(userId, Instant.now()).token())
    }

    private void loggedInAs(long id) {
        userStub.findById = { long uid -> new User(id: id, name: '山田', email: 'a@example.com') }
    }

    // ---- 未定義ルート・メソッド違い ----

    def "未定義の /api パスは JSON の 404 NOT_FOUND"() {
        expect:
        mvc().perform(R.get('/api/unknown')).andReturn().response.with {
            assert status == 404
            assert contentType.startsWith('application/json')
            assert contentAsString == '{"code":"NOT_FOUND","message":"ページが見つかりません"}'
            true
        }
        mvc().perform(R.get('/api')).andReturn().response.status == 404
    }

    def "メソッド違いは 405 ではなく JSON の 404（CSRF ヘッダーの有無にも依らない）"() {
        expect:
        mvc().perform(R.post('/api/me').with(XHR)).andReturn().response.status == 404
        mvc().perform(R.get('/api/auth/login')).andReturn().response.status == 404
        mvc().perform(R.post('/api/unknown')).andReturn().response.status == 404 // ヘッダー無しでも 403 にならない
        mvc().perform(R.put('/api/cart/items/1').with(XHR)).andReturn().response.contentAsString.contains('NOT_FOUND')
    }

    def "HEAD と OPTIONS は定義済みルートでも 404"() {
        expect:
        mvc().perform(R.head('/api/categories')).andReturn().response.status == 404
        mvc().perform(R.options('/api/categories')).andReturn().response.status == 404
    }

    // ---- CSRF・認証 ----

    def "状態変更は X-Requested-With が無いと 403 FORBIDDEN"() {
        expect:
        mvc().perform(R.post('/api/auth/login').contentType(MediaType.APPLICATION_JSON).content('{}')).andReturn().response.with {
            assert status == 403
            assert contentAsString.contains('"code":"FORBIDDEN"')
            true
        }
    }

    def "未ログインで /api/me や要ログイン API を呼ぶと 401 UNAUTHORIZED"() {
        expect:
        mvc().perform(R.get('/api/me')).andReturn().response.with {
            assert status == 401
            assert contentAsString.contains('"code":"UNAUTHORIZED"')
            true
        }
        mvc().perform(R.get('/api/cart')).andReturn().response.status == 401
        mvc().perform(R.patch('/api/cart/items/abc').with(XHR)).andReturn().response.status == 401 // パス ID の 404 より先
        mvc().perform(R.get('/api/checkout')).andReturn().response.status == 401
        mvc().perform(R.get('/api/orders/x')).andReturn().response.status == 401
    }

    def "不正な JWT は 401 にせず未ログイン扱い（公開 API は通る）"() {
        given:
        productStub.listCategories = { [] }

        expect:
        mvc().perform(R.get('/api/categories').cookie(new Cookie(JwtService.COOKIE_NAME, 'garbage')))
                .andReturn().response.status == 200
    }

    def "ログイン中なら /api/me に名前とカート数量を返す"() {
        given:
        loggedInAs(7)
        cartStub.sumQuantity = { long uid -> 3 }

        expect:
        mvc().perform(R.get('/api/me').cookie(loginCookie())).andReturn().response.with {
            assert status == 200
            assert JSON.readTree(contentAsString) == JSON.readTree('{"id":7,"name":"山田","email":"a@example.com","cartQuantity":3}')
            true
        }
    }

    // ---- JSON の読み取り ----

    def "不正な JSON・型違いは 400 BAD_REQUEST"() {
        expect:
        mvc().perform(R.post('/api/auth/login').with(XHR).contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn().response.with {
            assert status == 400
            assert contentAsString.contains('"code":"BAD_REQUEST"')
            true
        }

        where:
        body << ['{', '', '[]', '{"email": 1}', '{"password": true}']
    }

    // ---- ログイン・ログアウト ----

    def "存在しないメールアドレスとパスワード違いは同じ 401 LOGIN_FAILED"() {
        given:
        userStub.findByEmail = { String e -> e == 'a@example.com' ? new User(id: 7L, email: e, name: 'n', passwordHash: passwords.hash('pass1234')) : null }
        cartStub.sumQuantity = { long uid -> 0 }

        expect:
        [[email: 'nobody@example.com', password: 'pass1234'], [email: 'a@example.com', password: 'wrongpass1']].every { creds ->
            mvc().perform(R.post('/api/auth/login').with(XHR).contentType(MediaType.APPLICATION_JSON).content(json(creds)))
                    .andReturn().response.with { status == 401 && contentAsString.contains('"code":"LOGIN_FAILED"') }
        }
    }

    def "ログイン成功で JWT Cookie（HttpOnly・SameSite=Lax・24時間）を発行する"() {
        given:
        userStub.findByEmail = { String e -> new User(id: 7L, email: e, name: '山田', passwordHash: passwords.hash('pass1234')) }
        cartStub.sumQuantity = { long uid -> 2 }

        when:
        def res = mvc().perform(R.post('/api/auth/login').with(XHR).contentType(MediaType.APPLICATION_JSON)
                .content(json(email: ' A@Example.com ', password: 'pass1234'))).andReturn().response
        def setCookie = res.getHeader('Set-Cookie')

        then: '前後の空白を除き小文字にしたメールアドレスで照合される'
        res.status == 200
        JSON.readTree(res.contentAsString).get('cartQuantity').asInt() == 2
        setCookie.startsWith('ec-site_token=')
        setCookie.contains('Path=/')
        setCookie.contains('Max-Age=86400')
        setCookie.contains('HttpOnly')
        setCookie.contains('SameSite=Lax')
        !setCookie.contains('Secure')
        jwt.parse(setCookie.split(';')[0].split('=')[1]) == 7
    }

    def "ログアウトは 204 で Cookie を失効させる"() {
        when:
        def res = mvc().perform(R.post('/api/auth/logout').with(XHR)).andReturn().response

        then:
        res.status == 204
        res.getHeader('Set-Cookie').with {
            it.startsWith('ec-site_token=;') && it.contains('Max-Age=0') && it.contains('HttpOnly')
        }
    }

    // ---- 商品 ----

    def "商品詳細：パスの ID が数値でない・0 以下・存在しないなら 404"() {
        given:
        productStub.findPublished = { long id -> null }

        expect:
        ['abc', '0', '-1', '1.5', '99'].every { id ->
            mvc().perform(R.get("/api/products/$id")).andReturn().response.status == 404
        }
    }

    def "商品詳細：在庫と購入可能数を返す"() {
        given:
        productStub.findPublished = { long id ->
            new Product(id: id, name: 'コーヒー', price: 500, stockQuantity: 25, isPublished: true, categoryName: '食品')
        }

        expect:
        mvc().perform(R.get('/api/products/5')).andReturn().response.with {
            def n = JSON.readTree(contentAsString)
            assert status == 200
            assert n.get('maxQuantity').asInt() == 10
            assert n.get('inStock').asBoolean()
            assert n.get('categoryName').asText() == '食品'
            assert n.get('description').isNull() // 値が無い項目は省略せず null
            true
        }
    }

    def "商品検索：キーワードが101文字なら VALIDATION_ERROR"() {
        expect:
        mvc().perform(R.get('/api/products').param('keyword', 'あ' * 101)).andReturn().response.with {
            def n = JSON.readTree(contentAsString)
            assert status == 400
            assert n.get('code').asText() == 'VALIDATION_ERROR'
            assert n.get('fieldErrors').get('keyword').asText() == 'キーワードは100文字以内で入力してください'
            true
        }
    }

    def "商品検索：不正な page・categoryId は正規化して 200"() {
        given:
        productStub.count = { String p, Long c -> 45L }
        productStub.list = { String p, Long c, int offset, int limit ->
            [new Product(id: 1, name: 'A', price: 100, stockQuantity: 0)]
        }

        expect:
        mvc().perform(R.get('/api/products').param('page', 'x').param('categoryId', 'y')).andReturn().response.with {
            def n = JSON.readTree(contentAsString)
            assert status == 200
            assert n.get('page').asInt() == 1
            assert n.get('totalPages').asInt() == 3
            assert n.get('totalCount').asInt() == 45
            assert !n.get('items').get(0).get('inStock').asBoolean()
            true
        }
    }

    // ---- カート ----

    def "カート追加：productId が数値でなければ 404、数量が文字列なら 400 VALIDATION_ERROR"() {
        given:
        loggedInAs(7)
        productStub.findPublished = { long id -> id == 1 ? new Product(id: 1L, price: 100, stockQuantity: 5, isPublished: true) : null }
        def post = { String body ->
            mvc().perform(R.post('/api/cart/items').with(XHR).cookie(loginCookie()).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andReturn().response
        }

        expect:
        post('{"productId": "1", "quantity": 1}').status == 404
        post('{"productId": 2, "quantity": 1}').status == 404
        post('{"productId": 1, "quantity": "1"}').with { status == 400 && contentAsString.contains('VALIDATION_ERROR') }
        post('{"productId": 1, "quantity": 1.0}').status == 400
        post('{"productId": 1}').status == 400
        post('not json').with { status == 400 && contentAsString.contains('BAD_REQUEST') }
    }

    def "カート明細：パスの ID が数値でない・存在しないなら 404（ログイン済み）"() {
        given:
        loggedInAs(7)
        cartStub.findByIdAndUser = { long id, long uid -> null }

        expect:
        ['abc', '0', '5'].every { id ->
            mvc().perform(R.delete("/api/cart/items/$id").with(XHR).cookie(loginCookie())).andReturn().response.status == 404
        }
    }

    // ---- 想定外のエラー ----

    def "想定外の例外は 500 INTERNAL_ERROR（内部の詳細は返さない）"() {
        given:
        productStub.listCategories = { throw new IllegalStateException('secret detail') }

        expect:
        mvc().perform(R.get('/api/categories')).andReturn().response.with {
            assert status == 500
            assert contentAsString == '{"code":"INTERNAL_ERROR","message":"システムエラーが発生しました"}'
            true
        }
    }

    def "ユーザー取得で DB エラーなら 500"() {
        given:
        userStub.findById = { long id -> throw new IllegalStateException('db down') }
        productStub.listCategories = { [] }

        expect:
        mvc().perform(R.get('/api/categories').cookie(loginCookie())).andReturn().response.status == 500
    }

    // ---- 静的ファイル・SPA フォールバック ----

    def "フロントエンドが未ビルドなら、API 以外の GET は 404 の案内文"() {
        expect:
        mvc().perform(R.get('/products/1')).andReturn().response.with {
            assert status == 404
            assert contentType.startsWith('text/plain')
            true
        }
    }

    def "ビルド済みなら、実在するファイルはそのまま・それ以外は index.html を返す"() {
        given:
        Files.writeString(staticDir.resolve('index.html'), '<html>index</html>')
        Files.createDirectories(staticDir.resolve('assets'))
        Files.writeString(staticDir.resolve('assets/app.js'), 'console.log(1)')

        expect:
        mvc().perform(R.get('/products/1')).andReturn().response.with {
            assert status == 200 && contentAsString == '<html>index</html>' && contentType.startsWith('text/html')
            true
        }
        mvc().perform(R.get('/')).andReturn().response.contentAsString == '<html>index</html>'
        mvc().perform(R.get('/assets')).andReturn().response.contentAsString == '<html>index</html>' // ディレクトリは index
        mvc().perform(R.get('/assets/app.js')).andReturn().response.with {
            assert contentAsString == 'console.log(1)'
            assert contentType.contains('javascript')
            true
        }
        mvc().perform(R.get('/assets/missing.js')).andReturn().response.contentAsString == '<html>index</html>'
    }

    def "ディレクトリトラバーサルは staticDir の外を返さない"() {
        given:
        Files.writeString(staticDir.resolve('index.html'), '<html>index</html>')
        Files.writeString(staticDir.getParent().resolve('secret.txt'), 'SECRET')

        expect:
        mvc().perform(R.get('/../secret.txt')).andReturn().response.contentAsString != 'SECRET'
        mvc().perform(R.get('/a/../../secret.txt')).andReturn().response.contentAsString != 'SECRET'

        cleanup:
        Files.deleteIfExists(staticDir.getParent().resolve('secret.txt'))
    }

    def "API 以外でも GET 以外は JSON の 404"() {
        given:
        Files.writeString(staticDir.resolve('index.html'), '<html>index</html>')

        expect:
        mvc().perform(R.post('/anything')).andReturn().response.with {
            assert status == 404
            assert contentAsString.contains('NOT_FOUND')
            true
        }
        mvc().perform(R.delete('/')).andReturn().response.status == 404
    }
}
