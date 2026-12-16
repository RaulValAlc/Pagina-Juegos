package com.listajuegos.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI listaJuegosOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("ListaJuegos API")
                        .version("2.0")
                        .description("API REST de ListaJuegos: biblioteca, wishlist, comparador e historial de precios. "
                                + "Autenticación con JWT (cookie HttpOnly o cabecera Authorization: Bearer)."))
                .components(new Components().addSecuritySchemes("bearer",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearer"));
    }
}
