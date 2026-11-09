package ecsite.config;

import javax.sql.DataSource;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

/**
 * 設定値（環境変数）、DB 接続、パスワードのハッシュ化の Bean。
 * 設定値と DB 接続は実行時のみ（test プロファイルでは、テスト側がスタブを用意する）。
 */
@Configuration
@MapperScan("ecsite.mapper")
public class AppConfig {

    /** Go 版の bcrypt.DefaultCost（10）と同じ。 */
    @Bean
    public BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(10);
    }

    /** 環境変数から読む設定と、それを使う DB 接続。起動時に接続できなければ起動に失敗する。 */
    @Configuration
    @Profile("!test")
    static class Runtime {

        @Bean
        public AppProperties appProperties() {
            return AppProperties.fromEnv();
        }

        @Bean
        public DataSource dataSource(AppProperties props) {
            HikariConfig c = new HikariConfig();
            c.setJdbcUrl(props.jdbcUrl());
            c.setUsername(props.dbUser());
            c.setPassword(props.dbPassword());
            return new HikariDataSource(c);
        }
    }
}
