/**
 * Project : spring-concurrency-blueprint
 * Author  : Vinod Kumar Sakala (https://github.com/sssvrock)
 * LinkedIn: https://www.linkedin.com/in/vinod-kumar-sakala
 */
package com.vinodsakala.virtualthread.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Value("${spring.application.name}")
    private String applicationName;

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .components(new Components())
                .info(new Info()
                        .title(applicationName + " API Documentation")
                        .description("API Documentation for Spring Boot Virtual Thread Application")
                        .version("1.0.0")
                        .contact(new Contact()
                                .name("Vinod Sakala")
                                .email("vinodkumar.sakala@gmail.com")
                                .url("https://github.com/sssvrock"))
                        .license(new License()
                                .name("Apache 2.0")
                                .url("https://www.apache.org/licenses/LICENSE-2.0")))
                .servers(List.of(
                        new Server()
                                .url("http://localhost:8080")
                                .description("Development Server")
                ));
    }
}