package ecsite.web

import ecsite.web.Validators.FieldErrors
import spock.lang.Specification

class ValidatorsSpec extends Specification {

    private static Validators.Signup validSignup(Map overrides = [:]) {
        def r = new Validators.Signup(name: '山田 太郎', email: 'taro@example.com', password: 'pass1234',
                passwordConfirm: 'pass1234', phoneNumber: '09012345678')
        overrides.each { k, v -> r."$k" = v }
        return r
    }

    def "会員登録：前後の空白（全角含む）を除き、メールアドレスを小文字にする"() {
        given:
        def r = validSignup(name: '　山田 太郎 ', email: ' Taro@Example.COM ')

        when:
        def fe = Validators.validateSignup(r)

        then:
        fe.isEmpty()
        r.name == '山田 太郎'
        r.email == 'taro@example.com'
    }

    def "会員登録：#caseName"() {
        given:
        def r = validSignup(overrides)

        when:
        def fe = Validators.validateSignup(r).toMap()

        then:
        fe[field] == message

        where:
        caseName                 | overrides                                              | field             | message
        'name blank'             | [name: '　 ']                                           | 'name'            | '氏名を入力してください'
        'name too long'          | [name: 'あ' * 101]                                      | 'name'            | '氏名は100文字以内で入力してください'
        'email blank'            | [email: ' ']                                            | 'email'           | 'メールアドレスを入力してください'
        'email too long'         | [email: 'a' * 244 + '@example.com']                   | 'email'           | 'メールアドレスは255文字以内で入力してください'
        'email without dot'      | [email: 'user@localhost']                               | 'email'           | 'メールアドレスの形式が正しくありません'
        'password empty'         | [password: '']                                          | 'password'        | 'パスワードを入力してください'
        'password short'         | [password: 'pass123', passwordConfirm: 'pass123']       | 'password'        | 'パスワードは8〜64文字で入力してください'
        'password long'          | [password: 'a1' * 33]                                   | 'password'        | 'パスワードは8〜64文字で入力してください'
        'password full-width'    | [password: 'pass１２３４']                               | 'password'        | 'パスワードに使用できるのは半角英数字と記号のみです'
        'password space'         | [password: 'pass 1234']                                 | 'password'        | 'パスワードに使用できるのは半角英数字と記号のみです'
        'password letters only'  | [password: 'password']                                  | 'password'        | 'パスワードは英字と数字をそれぞれ1文字以上含めてください'
        'password no letters'    | [password: '1234!!!!']                                  | 'password'        | 'パスワードは英字と数字をそれぞれ1文字以上含めてください'
        'confirm empty'          | [passwordConfirm: '']                                   | 'passwordConfirm' | 'パスワード（確認）を入力してください'
        'confirm mismatch'       | [passwordConfirm: 'pass12345']                          | 'passwordConfirm' | 'パスワードが一致しません'
        'phone hyphen'           | [phoneNumber: '090-1234-5678']                          | 'phoneNumber'     | '電話番号はハイフンなしの半角数字10〜11桁で入力してください'
        'phone short'            | [phoneNumber: '012345678']                              | 'phoneNumber'     | '電話番号はハイフンなしの半角数字10〜11桁で入力してください'
    }

    def "会員登録：パスワードが不正なら確認用の一致は検査しない"() {
        when:
        def fe = Validators.validateSignup(validSignup(password: 'password', passwordConfirm: 'different1'))

        then:
        !fe.has('passwordConfirm')
    }

    def "会員登録：電話番号は任意で、空白だけなら空にする"() {
        given:
        def r = validSignup(phoneNumber: ' ')

        expect:
        Validators.validateSignup(r).isEmpty()
        r.phoneNumber == ''
    }

    def "メールアドレス末尾の改行は形式エラーにする"() {
        expect:
        Validators.validateSignup(validSignup(email: 'a@b.com\n')).isEmpty() // trim で除かれる
        Validators.validateSignup(validSignup(email: 'a@b\n.com')).has('email')
    }

    private static Map<String, String> validate(Map overrides = [:], FieldErrors fe) {
        def a = [recipientName: '山田 太郎', postalCode: '1234567', prefecture: '東京都', city: '千代田区',
                 addressLine: '1-1-1', building: '', phoneNumber: '0312345678'] + overrides
        Validators.validateNewAddress(a.recipientName, a.postalCode, a.prefecture, a.city, a.addressLine,
                a.building, a.phoneNumber, fe)
        return fe.toMap()
    }

    def "新しい配送先：#caseName"() {
        given:
        def fe = new FieldErrors()

        when:
        def errors = validate(overrides, fe)

        then:
        errors[field] == message
        errors.size() == 1

        where:
        caseName            | overrides                       | field           | message
        'recipient blank'   | [recipientName: '']             | 'recipientName' | '宛名を入力してください'
        'recipient long'    | [recipientName: 'あ' * 101]      | 'recipientName' | '宛名は100文字以内で入力してください'
        'postal blank'      | [postalCode: '']                | 'postalCode'    | '郵便番号を入力してください'
        'postal hyphen'     | [postalCode: '123-4567']        | 'postalCode'    | '郵便番号はハイフンなしの半角数字7桁で入力してください'
        'postal full-width' | [postalCode: '１２３４５６７']     | 'postalCode'    | '郵便番号はハイフンなしの半角数字7桁で入力してください'
        'prefecture blank'  | [prefecture: '']                | 'prefecture'    | '都道府県を選択してください'
        'prefecture unknown'| [prefecture: '東京']             | 'prefecture'    | '都道府県を選択してください'
        'city blank'        | [city: '']                      | 'city'          | '市区町村を入力してください'
        'city long'         | [city: 'あ' * 101]               | 'city'          | '市区町村は100文字以内で入力してください'
        'address line blank'| [addressLine: '']               | 'addressLine'   | '町名・番地を入力してください'
        'address line long' | [addressLine: 'あ' * 201]        | 'addressLine'   | '町名・番地は200文字以内で入力してください'
        'building long'     | [building: 'あ' * 201]           | 'building'      | '建物名は200文字以内で入力してください'
        'phone blank'       | [phoneNumber: '']               | 'phoneNumber'   | '電話番号を入力してください'
        'phone 12 digits'   | [phoneNumber: '090123456789']   | 'phoneNumber'   | '電話番号はハイフンなしの半角数字10〜11桁で入力してください'
    }

    def "新しい配送先：建物名は200文字ちょうどなら有効"() {
        given:
        def fe = new FieldErrors()

        when:
        validate(building: 'あ' * 200, fe)

        then:
        fe.isEmpty()
    }

    def "キーワードは trim 後100文字まで"() {
        expect:
        Validators.validateKeyword('　' + 'a' * 100 + ' ').with { it.error() == '' && it.keyword().length() == 100 }
        Validators.validateKeyword('あ' * 101).error() == 'キーワードは100文字以内で入力してください'
        Validators.validateKeyword(null).keyword() == ''
    }

    def "数量は1〜10の整数だけ有効"() {
        expect:
        Validators.validQuantity(value) == valid

        where:
        value | valid
        1L    | true
        10L   | true
        0L    | false
        11L   | false
        -1L   | false
        null  | false
    }

    def "支払方法は定義済みの3種類だけ有効"() {
        expect:
        Validators.validPaymentMethod(method) == valid

        where:
        method             | valid
        'CREDIT_CARD'      | true
        'BANK_TRANSFER'    | true
        'CASH_ON_DELIVERY' | true
        ''                 | false
        'credit_card'      | false
        'PAYPAY'           | false
    }
}
