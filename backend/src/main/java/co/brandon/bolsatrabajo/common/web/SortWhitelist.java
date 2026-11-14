package co.brandon.bolsatrabajo.common.web;

import java.util.List;
import java.util.Set;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import co.brandon.bolsatrabajo.common.error.ApiErrorDetail;
import co.brandon.bolsatrabajo.common.error.ApiException;
import co.brandon.bolsatrabajo.common.error.ErrorCode;

/** Lista blanca de propiedades ordenables de un listado: cualquier otra produce 400, nunca 500. */
public final class SortWhitelist {
    private SortWhitelist() {}

    public static Pageable require(Pageable pageable, Set<String> allowed) {
        for (Sort.Order order : pageable.getSort()) {
            if (!allowed.contains(order.getProperty())) {
                String message = "No se puede ordenar por '" + order.getProperty() + "'. Valores permitidos: "
                        + String.join(", ", allowed.stream().sorted().toList()) + ".";
                throw new ApiException(ErrorCode.INVALID_PARAMETER, ErrorCode.INVALID_PARAMETER.defaultMessage(),
                        List.of(new ApiErrorDetail("sort", "UNKNOWN_PROPERTY", message)));
            }
        }
        return pageable;
    }
}
