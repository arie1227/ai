package ecsite.config;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

/**
 * 環境変数から読む設定（ec-site/ec-site-web/.env.example。環境変数名は Go 版と同一）。
 */
public record AppProperties(
        String dbHost,
        String dbPort,
        String dbName,
        String dbUser,
        String dbPassword,
        String jwtSecret,
        boolean cookieSecure,
        String staticDir) {

    static final int MIN_JWT_SECRET_LENGTH = 32;

    public static AppProperties fromEnv() {
        return load(System::getenv);
    }

    /** 必須項目の欠落・JWT_SECRET の短さは IllegalStateException で返す。 */
    public static AppProperties load(UnaryOperator<String> getenv) {
        AppProperties p = new AppProperties(
                orDefault(getenv, "POSTGRES_HOST", "localhost"),
                orDefault(getenv, "POSTGRES_PORT", "5432"),
                nullToEmpty(getenv.apply("POSTGRES_DB")),
                nullToEmpty(getenv.apply("POSTGRES_USER")),
                nullToEmpty(getenv.apply("POSTGRES_PASSWORD")),
                nullToEmpty(getenv.apply("JWT_SECRET")),
                "true".equalsIgnoreCase(getenv.apply("COOKIE_SECURE")),
                orDefault(getenv, "STATIC_DIR", "../frontend/dist"));

        List<String> missing = new ArrayList<>();
        if (p.dbName.isEmpty()) missing.add("POSTGRES_DB");
        if (p.dbUser.isEmpty()) missing.add("POSTGRES_USER");
        if (p.dbPassword.isEmpty()) missing.add("POSTGRES_PASSWORD");
        if (p.jwtSecret.isEmpty()) missing.add("JWT_SECRET");
        if (!missing.isEmpty()) {
            throw new IllegalStateException(
                    "required environment variables are not set: " + String.join(", ", missing));
        }
        // Go 版の len() に合わせてバイト数で数える
        if (p.jwtSecret.getBytes(StandardCharsets.UTF_8).length < MIN_JWT_SECRET_LENGTH) {
            throw new IllegalStateException("JWT_SECRET must be at least " + MIN_JWT_SECRET_LENGTH + " characters");
        }
        return p;
    }

    /** ログ等に出ても秘密情報が漏れないよう、パスワードと署名鍵は伏せる。 */
    @Override
    public String toString() {
        return "AppProperties[dbHost=" + dbHost + ", dbPort=" + dbPort + ", dbName=" + dbName + ", dbUser=" + dbUser
                + ", dbPassword=****, jwtSecret=****, cookieSecure=" + cookieSecure + ", staticDir=" + staticDir + "]";
    }

    public String jdbcUrl() {
        return "jdbc:postgresql://" + dbHost + ":" + dbPort + "/" + dbName + "?sslmode=disable";
    }

    private static String orDefault(UnaryOperator<String> getenv, String name, String fallback) {
        String v = getenv.apply(name);
        return v == null || v.isEmpty() ? fallback : v;
    }

    private static String nullToEmpty(String v) {
        return v == null ? "" : v;
    }
}
