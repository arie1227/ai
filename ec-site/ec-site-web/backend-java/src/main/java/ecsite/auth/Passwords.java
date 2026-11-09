package ecsite.auth;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

/** bcrypt によるパスワードのハッシュ化と照合。 */
@Component
public class Passwords {

    private final BCryptPasswordEncoder encoder;

    public Passwords(BCryptPasswordEncoder encoder) {
        this.encoder = encoder;
    }

    public String hash(String password) {
        return encoder.encode(password);
    }

    public boolean check(String hash, String password) {
        try {
            return encoder.matches(password, hash);
        } catch (IllegalArgumentException e) {
            // 72 バイト超など bcrypt が扱えない入力は不一致として扱う
            return false;
        }
    }
}
