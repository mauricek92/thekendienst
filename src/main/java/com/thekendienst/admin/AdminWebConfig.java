package com.thekendienst.admin;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class AdminWebConfig implements WebMvcConfigurer {

    private final AdminTokenService tokenService;

    public AdminWebConfig(AdminTokenService tokenService) {
        this.tokenService = tokenService;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new AdminTokenInterceptor(tokenService))
                .addPathPatterns("/api/admin/**")
                .excludePathPatterns("/api/admin/unlock", "/api/admin/directory");
    }
}
