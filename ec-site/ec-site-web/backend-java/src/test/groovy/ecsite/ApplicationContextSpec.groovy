package ecsite

import java.lang.reflect.Proxy
import java.nio.file.Files
import java.nio.file.Path

import javax.sql.DataSource

import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders as R
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext

import ecsite.config.AppProperties
import spock.lang.Specification

/**
 * 本物の Spring コンテキスト（Bean の依存関係・MyBatis の XML 解析・インターセプタ登録・例外処理）が
 * DB なしで起動することと、実際の構成でのルーティングを確認する。
 * DataSource は呼ばれたら例外を投げるスタブ（DB を使う処理は 500 になる）。
 */
@SpringBootTest(classes = Application)
@ActiveProfiles('test')
@Import(ApplicationContextSpec.TestBeans)
class ApplicationContextSpec extends Specification {

    static final Path STATIC_DIR = Files.createTempDirectory(Path.of(System.getProperty('java.io.tmpdir')), 'static')

    @TestConfiguration
    static class TestBeans {
        @Bean
        AppProperties appProperties() {
            new AppProperties('localhost', '5432', 'db', 'u', 'p', '0123456789abcdef0123456789abcdef', false,
                    STATIC_DIR.toString())
        }

        @Bean
        DataSource dataSource() {
            (DataSource) Proxy.newProxyInstance(DataSource.classLoader, [DataSource] as Class[]) { proxy, method, args ->
                switch (method.name) {
                    case 'toString': return 'stub DataSource'
                    case 'hashCode': return 1
                    case 'equals': return proxy.is(args[0])
                    default: throw new UnsupportedOperationException('DB is not available in this test: ' + method.name)
                }
            }
        }
    }

    @Autowired
    WebApplicationContext context

    private MockMvc mvc() { MockMvcBuilders.webAppContextSetup(context).build() }

    def setupSpec() {
        Files.writeString(STATIC_DIR.resolve('index.html'), '<html>index</html>')
    }

    def "コンテキストが起動し、主要な Bean がそろう"() {
        expect:
        context.getBean(ecsite.auth.JwtService) != null
        context.getBean(ecsite.web.ApiInterceptor) != null
        context.getBean(ecsite.mapper.ProductMapper) != null
    }

    def "インターセプタが登録され、本物の構成でも CSRF 検査と 401 が効く"() {
        expect:
        mvc().perform(R.post('/api/auth/login')).andReturn().response.status == 403
        mvc().perform(R.get('/api/me')).andReturn().response.status == 401
        mvc().perform(R.get('/api/unknown')).andReturn().response.contentAsString.contains('NOT_FOUND')
    }

    def "DB が使えないときは 500 INTERNAL_ERROR の共通形式"() {
        expect:
        mvc().perform(R.get('/api/categories')).andReturn().response.with {
            assert status == 500
            assert contentAsString == '{"code":"INTERNAL_ERROR","message":"システムエラーが発生しました"}'
            true
        }
    }

    def "Spring 既定の /error は使わず、Go 版と同じく通常のフォールバックになる"() {
        expect:
        mvc().perform(R.get('/error')).andReturn().response.contentAsString == '<html>index</html>'
        mvc().perform(R.post('/error')).andReturn().response.with {
            assert status == 404
            assert contentAsString.contains('"code":"NOT_FOUND"')
            true
        }
    }

    def "API 以外への OPTIONS も JSON の 404"() {
        expect:
        ['/', '/products/1', '/api/categories'].every { path ->
            mvc().perform(R.options(path)).andReturn().response.with {
                status == 404 && contentAsString.contains('"code":"NOT_FOUND"')
            }
        }
    }
}
