package ecsite.web;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.databind.ObjectMapper;

import ecsite.apperr.ApiException;
import ecsite.auth.JwtService;
import ecsite.config.AppProperties;
import ecsite.model.User;
import ecsite.service.UserService;
import jakarta.servlet.http.HttpServletRequest;

/** A-01〜A-04：ログイン状態の取得、会員登録、ログイン、ログアウト。 */
@RestController
@RequestMapping("/api")
public class AuthController {

    private final AppProperties props;
    private final JwtService jwt;
    private final UserService users;
    private final ObjectMapper mapper;

    public AuthController(AppProperties props, JwtService jwt, UserService users, ObjectMapper mapper) {
        this.props = props;
        this.jwt = jwt;
        this.users = users;
        this.mapper = mapper;
    }

    /** A-01 GET /api/me */
    @GetMapping("/me")
    public UserService.Me me(HttpServletRequest request) {
        return users.me(Requests.requireUser(request));
    }

    /** A-02 POST /api/auth/signup */
    @PostMapping("/auth/signup")
    public ResponseEntity<UserService.Me> signup(HttpServletRequest request) {
        JsonBody body = JsonBody.read(request, mapper);
        Validators.Signup req = new Validators.Signup();
        req.name = body.string("name");
        req.email = body.string("email");
        req.password = body.string("password");
        req.passwordConfirm = body.string("passwordConfirm");
        req.phoneNumber = body.string("phoneNumber");

        Validators.FieldErrors fe = Validators.validateSignup(req);
        if (!fe.has("email") && users.emailExists(req.email)) {
            fe.add("email", "このメールアドレスは既に登録されています");
        }
        if (!fe.isEmpty()) {
            throw ApiException.validation(fe.toMap());
        }
        User u = users.register(new UserService.SignupInput(req.name, req.email, req.password, req.phoneNumber));
        return startSession(u, HttpStatus.CREATED);
    }

    /** A-03 POST /api/auth/login */
    @PostMapping("/auth/login")
    public ResponseEntity<UserService.Me> login(HttpServletRequest request) {
        JsonBody body = JsonBody.read(request, mapper);
        String email = Validators.trim(body.string("email")).toLowerCase(Locale.ROOT);
        User u = users.authenticate(email, body.string("password"));
        return startSession(u, HttpStatus.OK);
    }

    /** A-04 POST /api/auth/logout */
    @PostMapping("/auth/logout")
    public ResponseEntity<Void> logout() {
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, tokenCookie("", Duration.ZERO).toString())
                .build();
    }

    /** 新しい JWT を Cookie に入れ、A-01 と同じ形式でユーザーを返す。 */
    private ResponseEntity<UserService.Me> startSession(User u, HttpStatus status) {
        JwtService.Issued issued = jwt.issue(u.id, Instant.now());
        UserService.Me me = users.me(u);
        return ResponseEntity.status(status)
                .header(HttpHeaders.SET_COOKIE, tokenCookie(issued.token(), JwtService.TOKEN_TTL).toString())
                .body(me);
    }

    private ResponseCookie tokenCookie(String value, Duration maxAge) {
        return ResponseCookie.from(JwtService.COOKIE_NAME, value)
                .path("/")
                .maxAge(maxAge)
                .httpOnly(true)
                .secure(props.cookieSecure())
                .sameSite("Lax")
                .build();
    }
}
