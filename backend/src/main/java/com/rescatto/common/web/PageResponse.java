package com.rescatto.common.web;

import java.util.List;
import org.springframework.data.domain.Page;

/** Página de resultados con un formato estable para el frontend (sin exponer el Page de Spring). */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }
}
