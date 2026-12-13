package com.fincore.fincore_platform.common.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI fincoreOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("FinCore Platform API")
                        .description("Financial core banking platform with wallet management, " +
                                "double-entry ledger, and payment processing")
                        .version("1.0.0")
                        .contact(new Contact()
                                .name("Supuni Jayasinghe")
                                .email("supunijayasinghe80@gmail.com")))
                .servers(List.of(
                        new Server().url("http://localhost:8080").description("Local development")
                ));
    }
}
