package ch.oliumbi.platform.unclet.admin;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class UncletAdminConfiguration implements WebMvcConfigurer {

    private final UncletAdminAuthorization authorization;

    public UncletAdminConfiguration(UncletAdminAuthorization authorization) {
        this.authorization = authorization;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authorization).addPathPatterns("/api/v1/admin/unclet/**");
    }
}
