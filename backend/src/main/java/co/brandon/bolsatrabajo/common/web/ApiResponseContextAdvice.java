package co.brandon.bolsatrabajo.common.web;

import java.time.Clock;
import java.time.temporal.ChronoUnit;

import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

/**
 * Completa {@code timestamp} y {@code path} de los {@link ApiResponse} que salen de un controlador, para que los
 * controladores no necesiten la petición ni el reloj. No toca las respuestas que ya traen su contexto, como los
 * errores que construye {@code ApiErrorFactory}.
 */
@RestControllerAdvice
public class ApiResponseContextAdvice implements ResponseBodyAdvice<Object> {
    private final Clock clock;

    public ApiResponseContextAdvice(Clock clock) {
        this.clock = clock;
    }

    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        return true;
    }

    @Override
    public Object beforeBodyWrite(Object body, MethodParameter returnType, MediaType selectedContentType,
            Class<? extends HttpMessageConverter<?>> selectedConverterType, ServerHttpRequest request,
            ServerHttpResponse response) {
        if (body instanceof ApiResponse<?> envelope && !envelope.hasContext()) {
            String path = request instanceof ServletServerHttpRequest servlet
                    ? servlet.getServletRequest().getRequestURI()
                    : request.getURI().getPath();
            return envelope.withContext(clock.instant().truncatedTo(ChronoUnit.MILLIS), path);
        }
        return body;
    }
}
