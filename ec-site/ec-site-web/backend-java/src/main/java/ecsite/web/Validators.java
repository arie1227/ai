package ecsite.web;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

import ecsite.model.Reference;
import ecsite.service.OrderService.NewAddressInput;
import ecsite.service.ProductService;

/** 入力チェック（各画面設計書の「入力チェック内容」）。メッセージは Go 版と同一。 */
final class Validators {

    private Validators() {
    }

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern PASSWORD_CHARSET = Pattern.compile("^[\\x21-\\x7E]+$");
    private static final Pattern HAS_LETTER = Pattern.compile("[A-Za-z]");
    private static final Pattern HAS_DIGIT = Pattern.compile("[0-9]");
    private static final Pattern POSTAL_CODE = Pattern.compile("^[0-9]{7}$");
    private static final Pattern PHONE = Pattern.compile("^[0-9]{10,11}$");

    static final String MSG_QUANTITY_RANGE = "数量は1〜10の整数で入力してください";

    /** 項目ごとに最初のエラーだけを保持する。 */
    static final class FieldErrors {
        private final Map<String, String> map = new LinkedHashMap<>();

        void add(String field, String message) {
            map.putIfAbsent(field, message);
        }

        boolean has(String field) {
            return map.containsKey(field);
        }

        boolean isEmpty() {
            return map.isEmpty();
        }

        Map<String, String> toMap() {
            return map;
        }
    }

    /** 前後の半角・全角スペースなどを除く（Go の strings.TrimSpace と同じ Unicode の空白）。 */
    static String trim(String s) {
        int start = 0;
        int end = s.length();
        while (start < end && isSpace(s.codePointAt(start))) {
            start += Character.charCount(s.codePointAt(start));
        }
        while (end > start && isSpace(s.codePointBefore(end))) {
            end -= Character.charCount(s.codePointBefore(end));
        }
        return s.substring(start, end);
    }

    private static boolean isSpace(int cp) {
        return (cp >= 0x09 && cp <= 0x0D) || cp == 0x20 || cp == 0x85 || cp == 0xA0 || cp == 0x1680
                || (cp >= 0x2000 && cp <= 0x200A) || cp == 0x2028 || cp == 0x2029 || cp == 0x202F || cp == 0x205F
                || cp == 0x3000;
    }

    static int runeLen(String s) {
        return s.codePointCount(0, s.length());
    }

    /** SC-01 2.2。trim 後のキーワードとエラーメッセージ（無ければ ""）。 */
    record KeywordResult(String keyword, String error) {
    }

    static KeywordResult validateKeyword(String raw) {
        String k = trim(raw == null ? "" : raw);
        if (runeLen(k) > 100) {
            return new KeywordResult(k, "キーワードは100文字以内で入力してください");
        }
        return new KeywordResult(k, "");
    }

    /** 数量が 1〜10 の整数か。 */
    static boolean validQuantity(Long q) {
        return q != null && q >= 1 && q <= ProductService.MAX_QUANTITY_PER_ITEM;
    }

    /** 会員登録の入力。正規化後の値を保持する。 */
    static final class Signup {
        String name;
        String email;
        String password;
        String passwordConfirm;
        String phoneNumber;
    }

    /** SC-06 2.2。入力を正規化し、メールアドレスの重複（DB が必要）以外を検証する。 */
    static FieldErrors validateSignup(Signup r) {
        FieldErrors fe = new FieldErrors();
        r.name = trim(r.name);
        r.email = trim(r.email).toLowerCase(java.util.Locale.ROOT);
        r.phoneNumber = trim(r.phoneNumber);

        if (r.name.isEmpty()) {
            fe.add("name", "氏名を入力してください");
        } else if (runeLen(r.name) > 100) {
            fe.add("name", "氏名は100文字以内で入力してください");
        }

        if (r.email.isEmpty()) {
            fe.add("email", "メールアドレスを入力してください");
        } else if (runeLen(r.email) > 255) {
            fe.add("email", "メールアドレスは255文字以内で入力してください");
        } else if (!EMAIL.matcher(r.email).matches()) {
            fe.add("email", "メールアドレスの形式が正しくありません");
        }

        int n = runeLen(r.password);
        if (r.password.isEmpty()) {
            fe.add("password", "パスワードを入力してください");
        } else if (n < 8 || n > 64) {
            fe.add("password", "パスワードは8〜64文字で入力してください");
        } else if (!PASSWORD_CHARSET.matcher(r.password).matches()) {
            fe.add("password", "パスワードに使用できるのは半角英数字と記号のみです");
        } else if (!HAS_LETTER.matcher(r.password).find() || !HAS_DIGIT.matcher(r.password).find()) {
            fe.add("password", "パスワードは英字と数字をそれぞれ1文字以上含めてください");
        }

        if (r.passwordConfirm.isEmpty()) {
            fe.add("passwordConfirm", "パスワード（確認）を入力してください");
        } else if (!fe.has("password") && !r.passwordConfirm.equals(r.password)) {
            fe.add("passwordConfirm", "パスワードが一致しません");
        }

        if (!r.phoneNumber.isEmpty() && !PHONE.matcher(r.phoneNumber).matches()) {
            fe.add("phoneNumber", "電話番号はハイフンなしの半角数字10〜11桁で入力してください");
        }
        return fe;
    }

    /** SC-04 2.2。新しい配送先を正規化して検証し、エラーを fe に足す。 */
    static NewAddressInput validateNewAddress(String recipientName, String postalCode, String prefecture, String city,
            String addressLine, String building, String phoneNumber, FieldErrors fe) {
        NewAddressInput in = new NewAddressInput(trim(recipientName), trim(postalCode), trim(prefecture), trim(city),
                trim(addressLine), trim(building), trim(phoneNumber));

        requiredMax(fe, "recipientName", in.recipientName(), "宛名", 100);

        if (in.postalCode().isEmpty()) {
            fe.add("postalCode", "郵便番号を入力してください");
        } else if (!POSTAL_CODE.matcher(in.postalCode()).matches()) {
            fe.add("postalCode", "郵便番号はハイフンなしの半角数字7桁で入力してください");
        }

        if (!Reference.PREFECTURES.contains(in.prefecture())) {
            fe.add("prefecture", "都道府県を選択してください");
        }

        requiredMax(fe, "city", in.city(), "市区町村", 100);
        requiredMax(fe, "addressLine", in.addressLine(), "町名・番地", 200);

        if (runeLen(in.building()) > 200) {
            fe.add("building", "建物名は200文字以内で入力してください");
        }

        if (in.phoneNumber().isEmpty()) {
            fe.add("phoneNumber", "電話番号を入力してください");
        } else if (!PHONE.matcher(in.phoneNumber()).matches()) {
            fe.add("phoneNumber", "電話番号はハイフンなしの半角数字10〜11桁で入力してください");
        }
        return in;
    }

    private static void requiredMax(FieldErrors fe, String field, String value, String label, int max) {
        if (value.isEmpty()) {
            fe.add(field, label + "を入力してください");
        } else if (runeLen(value) > max) {
            fe.add(field, label + "は" + max + "文字以内で入力してください");
        }
    }

    static boolean validPaymentMethod(String m) {
        return Reference.PAYMENT_METHODS.contains(m);
    }
}
