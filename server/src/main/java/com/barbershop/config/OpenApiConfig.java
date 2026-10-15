package com.barbershop.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;

/** API docs, browsable at /swagger-ui.html */
@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI barbershopOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Fade Street Barbershop API")
                .description("Booking, catalog and staff API for the Fade Street barbershop website")
                .version("0.1"));
    }
}
