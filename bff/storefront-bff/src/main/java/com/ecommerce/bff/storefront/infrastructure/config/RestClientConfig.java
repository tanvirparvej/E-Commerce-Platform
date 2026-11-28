package com.ecommerce.bff.storefront.infrastructure.config;

import com.ecommerce.bff.storefront.infrastructure.client.HeaderPropagationInterceptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/**
 * Configures downstream RestClient beans with timeouts, base URLs, and header propagation.
 */
@Configuration
public class RestClientConfig {

    @Bean
    public HeaderPropagationInterceptor headerPropagationInterceptor() {
        return new HeaderPropagationInterceptor();
    }

    @Bean
    public RestClient catalogRestClient(
            ObjectProvider<RestClient.Builder> builderProvider,
            HeaderPropagationInterceptor interceptor,
            @Value("${services.catalog.url:http://localhost:8083}") String baseUrl,
            @Value("${services.connect-timeout-ms:2000}") long connectTimeoutMs,
            @Value("${services.read-timeout-ms:3000}") long readTimeoutMs
    ) {
        return buildClient(builderProvider, interceptor, baseUrl, connectTimeoutMs, readTimeoutMs);
    }

    @Bean
    public RestClient inventoryRestClient(
            ObjectProvider<RestClient.Builder> builderProvider,
            HeaderPropagationInterceptor interceptor,
            @Value("${services.inventory.url:http://localhost:8084}") String baseUrl,
            @Value("${services.connect-timeout-ms:2000}") long connectTimeoutMs,
            @Value("${services.read-timeout-ms:3000}") long readTimeoutMs
    ) {
        return buildClient(builderProvider, interceptor, baseUrl, connectTimeoutMs, readTimeoutMs);
    }

    @Bean
    public RestClient cartRestClient(
            ObjectProvider<RestClient.Builder> builderProvider,
            HeaderPropagationInterceptor interceptor,
            @Value("${services.cart.url:http://localhost:8085}") String baseUrl,
            @Value("${services.connect-timeout-ms:2000}") long connectTimeoutMs,
            @Value("${services.read-timeout-ms:3000}") long readTimeoutMs
    ) {
        return buildClient(builderProvider, interceptor, baseUrl, connectTimeoutMs, readTimeoutMs);
    }

    @Bean
    public RestClient userRestClient(
            ObjectProvider<RestClient.Builder> builderProvider,
            HeaderPropagationInterceptor interceptor,
            @Value("${services.user.url:http://localhost:8082}") String baseUrl,
            @Value("${services.connect-timeout-ms:2000}") long connectTimeoutMs,
            @Value("${services.read-timeout-ms:3000}") long readTimeoutMs
    ) {
        return buildClient(builderProvider, interceptor, baseUrl, connectTimeoutMs, readTimeoutMs);
    }

    @Bean
    public RestClient orderRestClient(
            ObjectProvider<RestClient.Builder> builderProvider,
            HeaderPropagationInterceptor interceptor,
            @Value("${services.order.url:http://localhost:8086}") String baseUrl,
            @Value("${services.connect-timeout-ms:2000}") long connectTimeoutMs,
            @Value("${services.read-timeout-ms:3000}") long readTimeoutMs
    ) {
        return buildClient(builderProvider, interceptor, baseUrl, connectTimeoutMs, readTimeoutMs);
    }

    @Bean
    public RestClient paymentRestClient(
            ObjectProvider<RestClient.Builder> builderProvider,
            HeaderPropagationInterceptor interceptor,
            @Value("${services.payment.url:http://localhost:8087}") String baseUrl,
            @Value("${services.connect-timeout-ms:2000}") long connectTimeoutMs,
            @Value("${services.read-timeout-ms:3000}") long readTimeoutMs
    ) {
        return buildClient(builderProvider, interceptor, baseUrl, connectTimeoutMs, readTimeoutMs);
    }

    @Bean
    public RestClient shippingRestClient(
            ObjectProvider<RestClient.Builder> builderProvider,
            HeaderPropagationInterceptor interceptor,
            @Value("${services.shipping.url:http://localhost:8089}") String baseUrl,
            @Value("${services.connect-timeout-ms:2000}") long connectTimeoutMs,
            @Value("${services.read-timeout-ms:3000}") long readTimeoutMs
    ) {
        return buildClient(builderProvider, interceptor, baseUrl, connectTimeoutMs, readTimeoutMs);
    }

    private RestClient buildClient(
            ObjectProvider<RestClient.Builder> builderProvider,
            HeaderPropagationInterceptor interceptor,
            String baseUrl,
            long connectTimeoutMs,
            long readTimeoutMs
    ) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
        requestFactory.setReadTimeout(Duration.ofMillis(readTimeoutMs));

        RestClient.Builder builder = builderProvider.getIfAvailable(RestClient::builder).clone();
        return builder
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .requestInterceptor(interceptor)
                .build();
    }
}
