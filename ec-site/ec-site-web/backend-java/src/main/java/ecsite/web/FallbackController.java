package ecsite.web;

import java.nio.file.Files;
import java.nio.file.Path;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UrlPathHelper;

import ecsite.apperr.ApiException;
import ecsite.config.AppProperties;
import jakarta.servlet.http.HttpServletRequest;

/**
 * どの API にも一致しなかったリクエストの受け皿（共通仕様 1.3）。
 * 未定義の /api パス・メソッド違い・GET 以外は JSON の 404。それ以外の GET は、ビルド済みフロントエンドの
 * ファイル、無ければ index.html を返す（React Router が画面を描画するため）。
 */
@RestController
public class FallbackController {

    private final Path staticDir;

    public FallbackController(AppProperties props) {
        this.staticDir = Path.of(props.staticDir()).toAbsolutePath().normalize();
    }

    // method を明示する。省略すると OPTIONS は Spring 自動応答（200）になり、Go 版の「GET/HEAD 以外は 404」と食い違う。
    // TRACE は Tomcat 既定（allowTrace=false）がここに届く前に 405 にするため指定しない
    @RequestMapping(value = "/**", method = { RequestMethod.GET, RequestMethod.HEAD, RequestMethod.POST,
            RequestMethod.PUT, RequestMethod.PATCH, RequestMethod.DELETE, RequestMethod.OPTIONS })
    public ResponseEntity<?> fallback(HttpServletRequest request) {
        // デコード済みの「アプリ内パス」。実行環境（コンテナ・テスト）に依らず取れる
        String path = UrlPathHelper.defaultInstance.getPathWithinApplication(request);
        String method = request.getMethod();
        boolean isGet = "GET".equals(method) || "HEAD".equals(method);
        if (path.equals("/api") || path.startsWith("/api/") || !isGet) {
            throw ApiException.notFound();
        }

        Path index = staticDir.resolve("index.html");
        if (!Files.isRegularFile(index)) {
            return ResponseEntity.status(404).contentType(MediaType.TEXT_PLAIN)
                    .body("frontend is not built: run npm run build in ec-site/ec-site-web/frontend");
        }
        // ".." を解決したうえで staticDir の外を指す場合は index.html にする
        Path file = staticDir.resolve("." + Path.of("/" + path).normalize()).normalize();
        Path target = file.startsWith(staticDir) && Files.isRegularFile(file) ? file : index;

        Resource body = new FileSystemResource(target);
        MediaType type = MediaTypeFactory.getMediaType(body).orElse(MediaType.APPLICATION_OCTET_STREAM);
        return ResponseEntity.ok().contentType(type).body(body);
    }
}
