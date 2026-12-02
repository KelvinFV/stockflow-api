package com.stockflow.shared.config;

import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.OpenAPI;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfiguration {

    @Bean
    public OpenAPI stockFlowOpenApi() {
        return new OpenAPI().info(new Info()
                .title("StockFlow API")
                .version("v1")
                .description("API REST para cadastro de produtos e parceiros, controle de estoque, "
                        + "criação e acompanhamento de pedidos e consultas de relatórios."));
    }
}
