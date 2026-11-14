package co.brandon.bolsatrabajo.common.web;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import co.brandon.bolsatrabajo.common.error.ApiErrorDetail;
import co.brandon.bolsatrabajo.common.error.ApiException;
import co.brandon.bolsatrabajo.common.error.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Rechaza con 400 los parámetros {@code page} y {@code size} inválidos en los endpoints paginados. Spring los
 * ignora en silencio; el contrato exige un error. Un {@code size} mayor al máximo configurado lo recorta Spring
 * a ese máximo (ver {@code spring.data.web.pageable.max-page-size}).
 */
public class PaginationParameterInterceptor implements HandlerInterceptor {
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (handler instanceof HandlerMethod method && acceptsPageable(method)) {
            requireInteger(request, "page", 0);
            requireInteger(request, "size", 1);
        }
        return true;
    }

    private static boolean acceptsPageable(HandlerMethod method) {
        return java.util.Arrays.stream(method.getMethodParameters())
                .anyMatch(parameter -> Pageable.class.isAssignableFrom(parameter.getParameterType()));
    }

    private static void requireInteger(HttpServletRequest request, String name, int minimum) {
        String value = request.getParameter(name);
        if (value == null) {
            return;
        }
        boolean valid;
        try {
            valid = Integer.parseInt(value.trim()) >= minimum;
        } catch (NumberFormatException exception) {
            valid = false;
        }
        if (!valid) {
            String message = "El parámetro '" + name + "' debe ser un entero mayor o igual a " + minimum + ".";
            throw new ApiException(ErrorCode.INVALID_PARAMETER, ErrorCode.INVALID_PARAMETER.defaultMessage(),
                    List.of(new ApiErrorDetail(name, "INVALID_VALUE", message)));
        }
    }
}
