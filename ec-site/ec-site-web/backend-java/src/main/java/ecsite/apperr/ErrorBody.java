package ecsite.apperr;

import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;

/** エラーレスポンスの本文 {code, message, fieldErrors?}。fieldErrors は空なら出さない。 */
public record ErrorBody(
        String code,
        String message,
        @JsonInclude(JsonInclude.Include.NON_EMPTY) Map<String, String> fieldErrors) {
}
