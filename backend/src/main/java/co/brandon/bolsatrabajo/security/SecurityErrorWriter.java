package co.brandon.bolsatrabajo.security;

import java.io.IOException;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

import co.brandon.bolsatrabajo.common.error.ApiErrorFactory;
import co.brandon.bolsatrabajo.common.error.ErrorCode;

import tools.jackson.databind.ObjectMapper;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Escribe los 401/403 de la capa de seguridad con el mismo cuerpo que el manejador global de errores. */
@Component
public class SecurityErrorWriter {
    private final ObjectMapper objectMapper;
    private final ApiErrorFactory errorFactory;

    public SecurityErrorWriter(ObjectMapper objectMapper, ApiErrorFactory errorFactory) {
        this.objectMapper = objectMapper;
        this.errorFactory = errorFactory;
    }

    public void write(HttpServletRequest request, HttpServletResponse response, ErrorCode code) throws IOException {
        response.setStatus(code.status().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getOutputStream(), errorFactory.create(request, code).body());
    }
}
