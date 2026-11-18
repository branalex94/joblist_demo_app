package co.brandon.bolsatrabajo.common.web;

import java.util.List;

import org.springframework.data.domain.Page;

/**
 * Cuerpo estable de toda colección: va dentro de {@code data} y no expone la serialización interna de Spring
 * ({@code pageable}, {@code sort}, {@code empty}, {@code first}, {@code last}).
 */
public record PageResponse<T>(List<T> content, PageInfo page) {
    public PageResponse {
        content = content == null ? List.of() : List.copyOf(content);
    }

    public static <T> PageResponse<T> of(Page<T> page) {
        return new PageResponse<>(page.getContent(),
                new PageInfo(page.getSize(), page.getNumber(), page.getTotalElements(), page.getTotalPages()));
    }

    public record PageInfo(int size, int number, long totalElements, int totalPages) {}
}
