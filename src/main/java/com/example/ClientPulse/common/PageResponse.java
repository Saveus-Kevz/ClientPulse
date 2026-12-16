package com.example.ClientPulse.common;

import org.springframework.data.domain.Page;

import java.util.List;

/**
 * Stable pagination payload. Spring's {@code Page} JSON shape is a framework
 * detail, so API responses expose this explicit record instead.
 */
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages());
    }
}
