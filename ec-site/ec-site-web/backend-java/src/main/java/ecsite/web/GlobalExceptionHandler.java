package ecsite.web;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import ecsite.apperr.ApiException;
import ecsite.apperr.ErrorBody;
import jakarta.servlet.http.HttpServletRequest;

/** 例外を共通のエラー形式 {code, message, fieldErrors?} にする。想定外の例外は 500 INTERNAL_ERROR。 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorBody> handleApi(ApiException e) {
        return respond(e);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorBody> handleUnexpected(Exception e, HttpServletRequest request) {
        log.error("internal error: {} {}", request.getMethod(), request.getRequestURI(), e);
        return respond(ApiException.internal());
    }

    private static ResponseEntity<ErrorBody> respond(ApiException e) {
        return ResponseEntity.status(HttpStatus.valueOf(e.status()))
                .contentType(MediaType.APPLICATION_JSON)
                .body(e.body());
    }
}
