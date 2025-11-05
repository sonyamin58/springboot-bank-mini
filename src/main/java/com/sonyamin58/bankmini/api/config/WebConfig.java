package com.sonyamin58.bankmini.api.config;


import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**") // semua endpoint
                .allowedOrigins("*") // bisa kamu batasi ke http://localhost:3000 jika perlu
                .allowedMethods("*");
    }
}
