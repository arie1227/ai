package ecsite.service;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import ecsite.apperr.ApiException;
import ecsite.auth.Passwords;
import ecsite.mapper.CartMapper;
import ecsite.mapper.UserMapper;
import ecsite.model.User;

import java.util.Map;

@Service
public class UserService implements UserFinder {

    static final String MSG_EMAIL_TAKEN = "このメールアドレスは既に登録されています";

    private final UserMapper users;
    private final CartMapper carts;
    private final Passwords passwords;

    public UserService(UserMapper users, CartMapper carts, Passwords passwords) {
        this.users = users;
        this.carts = carts;
        this.passwords = passwords;
    }

    /** GET /api/me（A-01）のレスポンス。 */
    public record Me(long id, String name, String email, int cartQuantity) {
    }

    @Override
    public User findById(long id) {
        return users.findById(id);
    }

    public Me me(User u) {
        return new Me(u.id, u.name, u.email, carts.sumQuantity(u.id));
    }

    public boolean emailExists(String email) {
        return users.existsByEmail(email);
    }

    /** 入力チェック・正規化済みの値。 */
    public record SignupInput(String name, String email, String password, String phoneNumber) {
    }

    public User register(SignupInput in) {
        User u = new User();
        u.email = in.email();
        u.passwordHash = passwords.hash(in.password());
        u.name = in.name();
        u.phoneNumber = in.phoneNumber().isEmpty() ? null : in.phoneNumber();
        try {
            users.insert(u);
        } catch (DuplicateKeyException e) {
            // 重複チェックの後に、別のリクエストが同じメールアドレスを登録した
            throw ApiException.validation(Map.of("email", MSG_EMAIL_TAKEN));
        }
        return u;
    }

    /**
     * メールアドレス（trim・小文字化済み）とパスワードを照合する。
     * メールアドレス不明とパスワード不一致は同じエラーにする。
     */
    public User authenticate(String email, String password) {
        if (email.isEmpty() || password.isEmpty()) {
            throw ApiException.loginFailed();
        }
        User u = users.findByEmail(email);
        if (u == null || !passwords.check(u.passwordHash, password)) {
            throw ApiException.loginFailed();
        }
        return u;
    }
}
