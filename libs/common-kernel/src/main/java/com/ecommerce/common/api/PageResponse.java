package com.ecommerce.common.api;

import java.util.List;

/**
 * Standard paginated read-side projection wrapper.
 */
public record PageResponse<T>(
        List<T> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean last
) {
}
