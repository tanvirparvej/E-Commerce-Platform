package com.ecommerce.bff.storefront;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Storefront Backend-for-Frontend (:8091) orchestrating parallel downstream reads on Java 21 Virtual Threads.
 */
@SpringBootApplication
public class StorefrontBffApplication {

    public static void main(String[] args) {
        SpringApplication.run(StorefrontBffApplication.class, args);
    }
}
