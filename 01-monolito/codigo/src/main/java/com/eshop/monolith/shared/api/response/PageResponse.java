package com.eshop.monolith.shared.api.response;

import com.eshop.monolith.shared.domain.model.Paged;
import java.util.List;
import java.util.function.Function;

/** Pagina de resultados: {@code page} desde 0. */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

    public static <D, T> PageResponse<T> from(Paged<D> paged, Function<? super D, ? extends T> mapper) {
        var totalPages = paged.size() == 0 ? 0 : (int) Math.ceil((double) paged.totalElements() / paged.size());
        return new PageResponse<>(
                paged.content().stream().<T>map(mapper).toList(),
                paged.page(),
                paged.size(),
                paged.totalElements(),
                totalPages);
    }
}
