package br.com.videonet.video.infrastructure.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

  @Bean
  OpenAPI openApi(@Value("${spring.application.name}") String nome) {
    return new OpenAPI()
        .components(
            new Components()
                .addSecuritySchemes(
                    "bearer",
                    new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("accessToken devolvido por POST /auth/login do Auth Service")))
        .info(
            new Info()
                .title("VideoNet Video Service")
                .description(
                    "API de vídeos: upload, status por usuário, download e orquestração da Saga de"
                        + " processamento.")
                .version("0.1.0")
                .summary(nome));
  }
}
