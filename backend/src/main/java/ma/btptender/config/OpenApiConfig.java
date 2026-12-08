package ma.btptender.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI btpTenderOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("BTP-Tender API")
                        .description("API de la plateforme d'appels d'offres BTP au Maroc")
                        .version("0.1.0"));
    }
}
