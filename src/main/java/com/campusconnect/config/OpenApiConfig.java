package com.campusconnect.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.*;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.*;

@Configuration
@Profile("dev")
public class OpenApiConfig {
    @Bean
    OpenAPI campusApi() {
        return new OpenAPI().info(new Info().title("CampusConnect API").version("1.0")
                .description("Sign in at /login in the same browser. Swagger sends the development CSRF cookie value on writes."))
                .schemaRequirement("session", new SecurityScheme().type(SecurityScheme.Type.APIKEY)
                        .in(SecurityScheme.In.COOKIE).name("JSESSIONID"));
    }

    @Bean
    OperationCustomizer documentAccess() {
        return (operation, method) -> {
            if (!method.hasMethodAnnotation(com.campusconnect.controller.api.PublicOperation.class)) {
                operation.addSecurityItem(new SecurityRequirement().addList("session"));
                operation.getResponses().addApiResponse("401", response("Sign-in required"));
            }
            operation.getResponses().addApiResponse("400", response("Invalid input"));
            operation.getResponses().addApiResponse("403", response("Access denied or CSRF token missing"));
            operation.getResponses().addApiResponse("404", response("Resource unavailable"));
            operation.getResponses().addApiResponse("409", response("The requested change conflicts with current data"));
            return operation;
        };
    }

    private io.swagger.v3.oas.models.responses.ApiResponse response(String description) {
        return new io.swagger.v3.oas.models.responses.ApiResponse().description(description);
    }
}
