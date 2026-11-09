package ecsite.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import ecsite.web.ApiInterceptor;

/** /api の各ルートの前に動くインターセプタを登録する（他の Bean を作る AppConfig とは分けて循環依存を避ける）。 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final ApiInterceptor apiInterceptor;

    public WebConfig(ApiInterceptor apiInterceptor) {
        this.apiInterceptor = apiInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(apiInterceptor).addPathPatterns("/api/**");
    }
}
