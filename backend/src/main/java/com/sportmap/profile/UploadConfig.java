package com.sportmap.profile;

import java.nio.file.Path;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 讓上傳的檔案可以用網址讀取：/uploads/avatars/xxx.jpg → 本機 uploads/avatars/xxx.jpg。
 * Serves uploaded files: /uploads/avatars/xxx.jpg maps to the local uploads/avatars/xxx.jpg.
 * App 顯示頭像時把 BASE_URL 接上 avatarUrl / The app prefixes avatarUrl with BASE_URL.
 */
@Configuration
public class UploadConfig implements WebMvcConfigurer {

    private final String location;

    public UploadConfig(@Value("${app.upload-dir:uploads}") String uploadDir) {
        this.location = Path.of(uploadDir).toAbsolutePath().toUri().toString();
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/uploads/**").addResourceLocations(location.endsWith("/") ? location : location + "/");
    }
}
