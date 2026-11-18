package co.brandon.bolsatrabajo.common.web;

import java.util.Set;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * Resuelve el {@link Pageable} de un listado: valida el orden pedido contra una lista blanca (un orden
 * desconocido es 400, nunca 500) y garantiza un orden determinista, el pedido o el del listado, con {@code id}
 * como desempate, para que dos páginas consecutivas no repitan ni omitan elementos.
 */
public final class PageRequests {
    /** Propiedades ordenables por defecto en los listados que no declaran otras. */
    public static final Set<String> DEFAULT_ALLOWED = Set.of("createdAt", "id");

    private static final String TIEBREAKER = "id";

    private PageRequests() {}

    public static Pageable resolve(Pageable pageable, Sort defaultSort, Set<String> allowed) {
        SortWhitelist.require(pageable, allowed);
        Sort sort = pageable.getSort().isSorted() ? pageable.getSort() : defaultSort;
        if (sort.getOrderFor(TIEBREAKER) == null) {
            sort = sort.and(Sort.by(TIEBREAKER));
        }
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);
    }

    public static Pageable resolve(Pageable pageable, Sort defaultSort) {
        return resolve(pageable, defaultSort, DEFAULT_ALLOWED);
    }
}
