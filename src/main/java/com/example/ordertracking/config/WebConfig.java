package com.example.ordertracking.config;

import java.nio.file.Path;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {
    private final Path uploads;

    public WebConfig(@Value("${app.upload-dir:uploads}") String uploadDir) {
        this.uploads = Path.of(uploadDir).toAbsolutePath().normalize();
    }

    /** Chỉ ảnh sản phẩm được công khai; ảnh giao hàng và chữ ký thì không. */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/uploads/products/**")
                .addResourceLocations("file:" + uploads.resolve("products") + "/");
    }
}
