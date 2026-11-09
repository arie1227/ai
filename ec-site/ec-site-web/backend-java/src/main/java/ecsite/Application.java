package ecsite;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import ecsite.config.AppProperties;
import ecsite.service.Times;

@SpringBootApplication
public class Application {

    public static void main(String[] args) {
        // 日時はすべて日本時間で扱う（共通仕様 1.3）。JDBC のセッション TimeZone もこの値になる
        TimeZone.setDefault(TimeZone.getTimeZone(Times.JST));

        // 必須の環境変数が無い場合は、Go 版と同様に起動せず終了する
        try {
            AppProperties.fromEnv();
        } catch (IllegalStateException e) {
            System.err.println(e.getMessage());
            System.exit(1);
        }
        SpringApplication.run(Application.class, args);
    }
}
