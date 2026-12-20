package ecsite.web;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import ecsite.service.Times;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * アクセスログを標準出力に 1 行出す（メソッド・パス・クエリ文字列・ステータス）。
 * 画面試験（screen-test）の appLog が "/api/products?" などを探すため、クエリ文字列も含める。
 * ファイルへの追記は app-run.sh の tee に任せ、アプリ側ではファイルに書かない（二重記録の防止）。
 */
@Component
public class AccessLogFilter extends OncePerRequestFilter {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy/MM/dd - HH:mm:ss");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long start = System.nanoTime();
        try {
            chain.doFilter(request, response);
        } finally {
            String query = request.getQueryString();
            String target = query == null ? request.getRequestURI() : request.getRequestURI() + "?" + query;
            double ms = (System.nanoTime() - start) / 1_000_000.0;
            System.out.printf("[ACCESS] %s | %d | %.3fms | %s \"%s\"%n",
                    TIME.format(LocalDateTime.now(Times.JST)), response.getStatus(), ms, request.getMethod(), target);
            System.out.flush();
        }
    }
}
