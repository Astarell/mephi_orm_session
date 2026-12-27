package com.mephi.eduplatform.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI eduPlatformOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Edu Platform API")
                .version("1.0.0")
                .description("""
                        REST API учебной платформы: курсы, модули, уроки, задания и решения,
                        тесты, запись на курсы, отзывы, сертификаты и уведомления.
                        Аутентификация не включена: роли пользователей проверяются бизнес-логикой.
                        """)
                .contact(new Contact().name("MEPhI ORM course project")));
    }
}
