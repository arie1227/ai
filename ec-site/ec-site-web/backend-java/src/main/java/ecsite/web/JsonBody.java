package ecsite.web;

import java.io.IOException;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import ecsite.apperr.ApiException;
import jakarta.servlet.http.HttpServletRequest;

/**
 * リクエスト JSON の読み取り。Go 版（encoding/json でのバインド）の挙動に合わせる。
 * <ul>
 * <li>構文エラー・空本文・オブジェクト以外は 400 BAD_REQUEST（本文が null リテラルのときは項目なしとして扱う）</li>
 * <li>項目名は大文字小文字を区別せず、名前が異なる表記（name と NAME）が複数あれば後に書かれたものを採用する。
 *     完全に同じ名前の重複は Jackson が先に 1 つにまとめるため、最後の値が先頭の位置に入る（Go 版との既知の差）。
 *     未知の項目は無視する</li>
 * <li>文字列項目に数値・真偽値・配列・オブジェクトを入れたら 400。null と項目欠落は空文字</li>
 * </ul>
 */
final class JsonBody {

    private static final JsonBody EMPTY = new JsonBody(null);

    private final JsonNode node;

    private JsonBody(JsonNode node) {
        this.node = node;
    }

    static JsonBody read(HttpServletRequest request, ObjectMapper mapper) {
        JsonNode root;
        try {
            root = mapper.readTree(request.getInputStream());
        } catch (IOException e) {
            throw ApiException.badRequest();
        }
        if (root == null || root.isMissingNode()) {
            throw ApiException.badRequest(); // 空の本文
        }
        if (root.isNull()) {
            return EMPTY;
        }
        if (!root.isObject()) {
            throw ApiException.badRequest();
        }
        return new JsonBody(root);
    }

    /** 項目の値。項目が無ければ null（JSON の null は NullNode）。 */
    JsonNode raw(String name) {
        if (node == null) {
            return null;
        }
        JsonNode found = null;
        for (Map.Entry<String, JsonNode> e : node.properties()) {
            if (e.getKey().equalsIgnoreCase(name)) {
                found = e.getValue();
            }
        }
        return found;
    }

    String string(String name) {
        JsonNode v = raw(name);
        if (v == null || v.isNull()) {
            return "";
        }
        if (!v.isTextual()) {
            throw ApiException.badRequest();
        }
        return v.asText();
    }

    /** オブジェクト項目。無い・null なら null、オブジェクト以外は 400。 */
    JsonBody object(String name) {
        JsonNode v = raw(name);
        if (v == null || v.isNull()) {
            return null;
        }
        if (!v.isObject()) {
            throw ApiException.badRequest();
        }
        return new JsonBody(v);
    }

    /** JSON の整数だけを受け付ける（文字列・小数・null・範囲外は不可）。 */
    static Long integer(JsonNode v) {
        if (v == null || !v.isIntegralNumber() || !v.canConvertToLong()) {
            return null;
        }
        return v.asLong();
    }
}
