package ch.oliumbi.platform.jublawoma.admin;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class JublawomaAdminConfiguration implements WebMvcConfigurer {

    private final JublawomaAdminAuthorization authorization;

    public JublawomaAdminConfiguration(JublawomaAdminAuthorization authorization) {
        this.authorization = authorization;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authorization).addPathPatterns("/api/v1/admin/jublawoma/**");
    }
}
