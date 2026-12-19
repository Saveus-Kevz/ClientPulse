package com.example.ClientPulse.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MapSchema;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI clientPulseOpenApi() {
        SecurityScheme bearerAuth = new SecurityScheme()
                .type(SecurityScheme.Type.HTTP)
                .scheme("bearer")
                .bearerFormat("JWT");

        Components components = new Components()
                .addSecuritySchemes("bearerAuth", bearerAuth);

        return new OpenAPI()
                .info(new Info()
                        .title("ClientPulse API")
                        .version("0.0.1-SNAPSHOT")
                        .description("Mini CRM API for stateless JWT authentication and shared customer management."))
                .components(components);
    }

    @Bean
    public OpenApiCustomizer problemDetailSchemaCustomizer() {
        Schema<?> errors = new MapSchema().additionalProperties(new StringSchema());
        Schema<?> problemDetail = new ObjectSchema();
        problemDetail.addProperty("type", new StringSchema().format("uri"));
        problemDetail.addProperty("title", new StringSchema());
        problemDetail.addProperty("status", new IntegerSchema().format("int32"));
        problemDetail.addProperty("detail", new StringSchema());
        problemDetail.addProperty("instance", new StringSchema().format("uri"));
        problemDetail.addProperty("errors", errors);

        return openApi -> {
            if (openApi.getComponents() == null) {
                openApi.setComponents(new Components());
            }
            openApi.getComponents().addSchemas("ProblemDetail", problemDetail);
        };
    }
}
