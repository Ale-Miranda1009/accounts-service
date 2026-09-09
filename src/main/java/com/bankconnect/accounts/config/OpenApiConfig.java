package com.bankconnect.accounts.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI accountsServiceOpenApi() {
        return new OpenAPI().info(new Info()
                .title("BankConnect - accounts-service")
                .version("1.0.0")
                .description("API REST para la gestion de clientes, cuentas bancarias y "
                        + "transacciones (depositos, retiros y transferencias).")
                .contact(new Contact().name("BankConnect")));
    }
}
