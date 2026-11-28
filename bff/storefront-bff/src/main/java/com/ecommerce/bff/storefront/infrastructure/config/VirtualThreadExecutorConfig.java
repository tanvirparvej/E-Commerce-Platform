package com.ecommerce.bff.storefront.infrastructure.config;

import com.ecommerce.bff.storefront.infrastructure.context.ContextPropagatingExecutor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.Executors;

/**
 * Configures the Java 21 Virtual Thread executor used for parallel downstream BFF orchestration.
 */
@Configuration
public class VirtualThreadExecutorConfig {

    @Bean(name = "virtualThreadExecutor", destroyMethod = "close")
    public ContextPropagatingExecutor virtualThreadExecutor() {
        return new ContextPropagatingExecutor(Executors.newVirtualThreadPerTaskExecutor());
    }
}
