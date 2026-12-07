package ru.nodewatch.config;

import jakarta.servlet.http.*;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.*;
import org.springframework.web.servlet.config.annotation.*;
import ru.nodewatch.controller.ExportController;
import ru.nodewatch.dto.PreparedExport;

@Configuration(proxyBeanMethods = false)
public class ExportWebConfiguration implements WebMvcConfigurer {
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                    Object handler, Exception exception) throws Exception {
                // Страхует ошибку до запуска асинхронного callback; close идемпотентен.
                if (request.getAttribute(ExportController.FILE_ATTRIBUTE) instanceof PreparedExport file) file.close();
            }
        }).addPathPatterns("/api/v1/*/export");
    }
}
