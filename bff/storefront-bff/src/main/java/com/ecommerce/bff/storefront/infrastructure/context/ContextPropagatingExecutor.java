package com.ecommerce.bff.storefront.infrastructure.context;

import org.slf4j.MDC;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;

/**
 * Executor wrapper that propagates MDC, BffRequestContext, RequestContextHolder, and SecurityContext onto virtual threads.
 */
public class ContextPropagatingExecutor implements Executor, AutoCloseable {

    private final ExecutorService delegate;

    public ContextPropagatingExecutor(ExecutorService delegate) {
        this.delegate = delegate;
    }

    @Override
    public void execute(Runnable command) {
        Map<String, String> capturedMdc = MDC.getCopyOfContextMap();
        BffRequestContext.Headers capturedHeaders = BffRequestContext.snapshot();
        RequestAttributes capturedRequestAttrs = RequestContextHolder.getRequestAttributes();
        SecurityContext capturedSecurity = SecurityContextHolder.getContext();

        delegate.execute(() -> {
            Map<String, String> previousMdc = MDC.getCopyOfContextMap();
            BffRequestContext.Headers previousHeaders = BffRequestContext.get();
            RequestAttributes previousRequestAttrs = RequestContextHolder.getRequestAttributes();
            SecurityContext previousSecurity = SecurityContextHolder.getContext();
            try {
                if (capturedMdc != null) {
                    MDC.setContextMap(capturedMdc);
                } else {
                    MDC.clear();
                }
                BffRequestContext.set(capturedHeaders);
                RequestContextHolder.setRequestAttributes(capturedRequestAttrs);
                if (capturedSecurity != null) {
                    SecurityContextHolder.setContext(capturedSecurity);
                } else {
                    SecurityContextHolder.clearContext();
                }
                command.run();
            } finally {
                if (previousMdc != null) {
                    MDC.setContextMap(previousMdc);
                } else {
                    MDC.clear();
                }
                BffRequestContext.set(previousHeaders);
                RequestContextHolder.setRequestAttributes(previousRequestAttrs);
                SecurityContextHolder.setContext(previousSecurity);
            }
        });
    }

    @Override
    public void close() {
        delegate.close();
    }
}
