package com.ecommerce.cart.infrastructure.config;

import com.ecommerce.common.correlation.CorrelationIdConstants;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/**
 * Configures RestClient beans with timeouts and X-Correlation-ID propagation.
 */
@Configuration
public class RestClientConfig {

    @Bean
    public RestClient catalogRestClient(
            ObjectProvider<RestClient.Builder> builderProvider,
            @Value("${services.catalog.url:http://localhost:8083}") String catalogServiceUrl
    ) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(2));
        requestFactory.setReadTimeout(Duration.ofSeconds(3));

        RestClient.Builder builder = builderProvider.getIfAvailable(RestClient::builder);
        return builder
                .baseUrl(catalogServiceUrl)
                .requestFactory(requestFactory)
                .requestInterceptor((request, body, execution) -> {
                    String correlationId = MDC.get(CorrelationIdConstants.MDC_KEY);
                    if (correlationId != null && !correlationId.isBlank()) {
                        request.getHeaders().set(CorrelationIdConstants.HEADER_NAME, correlationId);
                    }
                    return execution.execute(request, body);
                })
                .build();
    }
}
