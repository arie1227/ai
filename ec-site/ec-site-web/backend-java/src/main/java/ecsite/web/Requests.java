package ecsite.web;

import ecsite.apperr.ApiException;
import ecsite.model.User;
import ecsite.service.ProductService;
import jakarta.servlet.http.HttpServletRequest;

/** コントローラー共通の補助処理。 */
final class Requests {

    private Requests() {
    }

    static final String CURRENT_USER = "ecsite.currentUser";

    /** ログイン中のユーザー。未ログインなら null。 */
    static User currentUser(HttpServletRequest request) {
        return (User) request.getAttribute(CURRENT_USER);
    }

    /** ログイン必須の API 用。未ログインなら 401。 */
    static User requireUser(HttpServletRequest request) {
        User u = currentUser(request);
        if (u == null) {
            throw ApiException.unauthorized();
        }
        return u;
    }

    /** 数値のパスパラメーター。数値以外・0 以下は 404。 */
    static long pathId(String raw) {
        Long id = ProductService.parseLong(raw);
        if (id == null || id <= 0) {
            throw ApiException.notFound();
        }
        return id;
    }
}
