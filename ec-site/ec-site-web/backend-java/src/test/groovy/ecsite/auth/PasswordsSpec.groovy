package ecsite.auth

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import spock.lang.Specification

class PasswordsSpec extends Specification {

    def passwords = new Passwords(new BCryptPasswordEncoder(10))

    def "ハッシュ化したパスワードを照合できる"() {
        when:
        def hash = passwords.hash('pass1234')

        then:
        hash != 'pass1234'
        passwords.check(hash, 'pass1234')
        !passwords.check(hash, 'pass12345')
    }

    def "bcrypt が扱えない長すぎる入力は不一致として扱う"() {
        given:
        def hash = passwords.hash('pass1234')

        expect:
        !passwords.check(hash, 'a1' * 50)
    }
}
