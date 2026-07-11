package org.taskmanager.jlortega.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfiguration {

    @Bean
    public OpenAPI taskManagerOpenApi() {
        return new OpenAPI()
                .components(new Components().addSecuritySchemes(
                        "bearerAuth",
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")))
                .info(new Info()
                        .title("Task Manager API")
                        .description("API REST para gestionar tareas")
                        .version("v1"));
    }

    @Bean
    public GroupedOpenApi taskManagerV1Api() {
        return GroupedOpenApi.builder()
                .group("task-manager-v1")
                .pathsToMatch("/api/v1/**")
                .build();
    }
}
