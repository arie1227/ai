package ecsite.web;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import com.fasterxml.jackson.databind.ObjectMapper;

import ecsite.apperr.ApiException;
import ecsite.auth.JwtService;
import ecsite.model.User;
import ecsite.service.UserFinder;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * /api の各ルートの前に動く。Go 版の /api グループのミドルウェアと同じ順序で、
 * (1) 状態変更リクエストの X-Requested-With 検査（403）、(2) JWT Cookie からのユーザー読み込みを行う。
 * 定義のない /api パスは FallbackController に回り、ここでは何もしない（Go 版の NoRoute と同じく 404）。
 */
@Component
public class ApiInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(ApiInterceptor.class);

    private final JwtService jwt;
    private final UserFinder users;
    private final ObjectMapper mapper;

    public ApiInterceptor(JwtService jwt, UserFinder users, ObjectMapper mapper) {
        this.jwt = jwt;
        this.users = users;
        this.mapper = mapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        if (handler instanceof HandlerMethod hm && hm.getBeanType() == FallbackController.class) {
            return true;
        }
        String method = request.getMethod();
        // Spring が自動で受ける HEAD / OPTIONS は、Go 版では未定義ルートなので 404 にする
        if ("HEAD".equals(method) || "OPTIONS".equals(method)) {
            return reject(response, ApiException.notFound());
        }
        switch (method) {
            case "POST", "PUT", "PATCH", "DELETE" -> {
                if (!"XMLHttpRequest".equals(request.getHeader("X-Requested-With"))) {
                    return reject(response, ApiException.forbidden());
                }
            }
            default -> {
            }
        }

        // 無効・期限切れ・未登録ユーザーの JWT は未ログイン扱い。ユーザー取得の DB エラーだけ 500
        String token = cookieValue(request, JwtService.COOKIE_NAME);
        if (token != null && !token.isEmpty()) {
            long userId;
            try {
                userId = jwt.parse(token);
            } catch (JwtException | IllegalArgumentException e) {
                return true;
            }
            try {
                User u = users.findById(userId);
                if (u != null) {
                    request.setAttribute(Requests.CURRENT_USER, u);
                }
            } catch (RuntimeException e) {
                log.error("internal error: load user {}", userId, e);
                return reject(response, ApiException.internal());
            }
        }
        return true;
    }

    private boolean reject(HttpServletResponse response, ApiException e) throws IOException {
        response.setStatus(e.status());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        mapper.writeValue(response.getOutputStream(), e.body());
        return false;
    }

    private static String cookieValue(HttpServletRequest request, String name) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie c : cookies) {
            if (name.equals(c.getName())) {
                return c.getValue();
            }
        }
        return null;
    }
}
