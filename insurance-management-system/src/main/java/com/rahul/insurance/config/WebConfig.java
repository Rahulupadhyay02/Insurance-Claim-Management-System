package com.rahul.insurance.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.lang.NonNull;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

import java.io.IOException;

/**
 * Serves the built React app (copied into /static by the Docker build).
 * Unknown paths like /staff/claims/5 get index.html, so React Router can handle them.
 * API, actuator and Swagger paths are never rewritten.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/**")
            .addResourceLocations("classpath:/static/")
            .resourceChain(true)
            .addResolver(new PathResourceResolver() {
                @Override
                protected Resource getResource(@NonNull String path, @NonNull Resource location) throws IOException {
                    Resource requested = location.createRelative(path);
                    if (requested.exists() && requested.isReadable()) return requested;
                    if (path.startsWith("api/") || path.startsWith("actuator") || path.startsWith("v3/")
                        || path.startsWith("swagger-ui") || path.contains(".")) {
                        return null;
                    }
                    Resource index = new ClassPathResource("/static/index.html");
                    return index.exists() ? index : null;
                }
            });
    }
}
