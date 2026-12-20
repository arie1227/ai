package ecsite.apperr;

import java.util.Map;

/**
 * 共通形式でクライアントに返す API エラー（ec-site-docs/詳細設計/02_API設計書/ec-site-API共通仕様書.md 1.2）。
 */
public class ApiException extends RuntimeException {

    private final int status;
    private final String code;
    private final String message;
    private final Map<String, String> fieldErrors;

    public ApiException(int status, String code, String message) {
        this(status, code, message, null);
    }

    private ApiException(int status, String code, String message, Map<String, String> fieldErrors) {
        super(code + ": " + message, null, false, false); // スタックトレース不要
        this.status = status;
        this.code = code;
        this.fieldErrors = fieldErrors;
        this.message = message;
    }

    public int status() { return status; }
    public String code() { return code; }
    public String clientMessage() { return message; }
    public Map<String, String> fieldErrors() { return fieldErrors; }

    public ErrorBody body() {
        return new ErrorBody(code, message, fieldErrors);
    }

    public static ApiException validation(Map<String, String> fieldErrors) {
        return new ApiException(400, "VALIDATION_ERROR", "入力内容に誤りがあります", fieldErrors);
    }

    public static ApiException badRequest() {
        return new ApiException(400, "BAD_REQUEST", "リクエストが不正です");
    }

    public static ApiException unauthorized() {
        return new ApiException(401, "UNAUTHORIZED", "ログインしてください");
    }

    public static ApiException loginFailed() {
        return new ApiException(401, "LOGIN_FAILED", "メールアドレスまたはパスワードが正しくありません");
    }

    public static ApiException forbidden() {
        return new ApiException(403, "FORBIDDEN", "リクエストが不正です");
    }

    public static ApiException notFound() {
        return new ApiException(404, "NOT_FOUND", "ページが見つかりません");
    }

    public static ApiException internal() {
        return new ApiException(500, "INTERNAL_ERROR", "システムエラーが発生しました");
    }

    public static ApiException cartEmpty() {
        return new ApiException(409, "CART_EMPTY", "カートに商品が入っていません");
    }

    public static ApiException cartNotPurchasable() {
        return new ApiException(409, "CART_NOT_PURCHASABLE",
                "購入できない商品がカートに含まれています。数量を変更するか削除してください");
    }

    public static ApiException orderConflict() {
        return new ApiException(409, "ORDER_CONFLICT",
                "他のお客様の購入と重なったため注文を確定できませんでした。カートの内容を確認して、もう一度お試しください");
    }
}
