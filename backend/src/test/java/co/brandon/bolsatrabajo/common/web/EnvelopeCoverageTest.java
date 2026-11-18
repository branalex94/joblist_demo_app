package co.brandon.bolsatrabajo.common.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ResolvableType;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import co.brandon.bolsatrabajo.PostgresIntegrationTest;

/**
 * Hace cumplir el contrato: todo endpoint de la aplicación devuelve {@code ApiResponse<...>} (o un
 * {@code ResponseEntity} de uno). Un controlador nuevo con otra forma —un DTO suelto, una lista, una página de
 * Spring, un {@code void}— rompe esta prueba, de modo que el estándar no depende de la disciplina de cada autor.
 */
class EnvelopeCoverageTest extends PostgresIntegrationTest {
    private static final String APPLICATION_PACKAGE = "co.brandon.bolsatrabajo";

    @Autowired private RequestMappingHandlerMapping handlerMapping;

    @Test
    void everyEndpointOfTheApplicationReturnsTheEnvelope() {
        List<HandlerMethod> handlers = handlerMapping.getHandlerMethods().values().stream()
                .filter(handler -> handler.getBeanType().getPackageName().startsWith(APPLICATION_PACKAGE))
                .toList();

        assertThat(handlers).as("handlers de la aplicación").hasSizeGreaterThan(40);
        assertThat(violations(handlers)).as("endpoints que no devuelven ApiResponse").isEmpty();
    }

    @Test
    void theCheckDetectsEveryShapeThatBreaksTheContract() {
        List<HandlerMethod> offenders = java.util.Arrays.stream(Offender.class.getDeclaredMethods())
                .map(method -> new HandlerMethod(new Offender(), method)).toList();

        assertThat(violations(offenders)).hasSize(offenders.size())
                .anyMatch(message -> message.contains("rawDto"))
                .anyMatch(message -> message.contains("list"))
                .anyMatch(message -> message.contains("springPage"))
                .anyMatch(message -> message.contains("nothing"))
                .anyMatch(message -> message.contains("looseEntity"));
    }

    @Test
    void theCheckAcceptsTheEnvelopeAndAnEntityOfTheEnvelope() {
        List<HandlerMethod> compliant = java.util.Arrays.stream(Compliant.class.getDeclaredMethods())
                .map(method -> new HandlerMethod(new Compliant(), method)).toList();

        assertThat(compliant).hasSize(2);
        assertThat(violations(compliant)).isEmpty();
    }

    static List<String> violations(Collection<HandlerMethod> handlers) {
        return handlers.stream().filter(handler -> !returnsEnvelope(handler.getMethod()))
                .map(handler -> handler.getBeanType().getSimpleName() + "#" + handler.getMethod().getName()
                        + " devuelve " + ResolvableType.forMethodReturnType(handler.getMethod()))
                .sorted().toList();
    }

    private static boolean returnsEnvelope(Method method) {
        ResolvableType type = ResolvableType.forMethodReturnType(method);
        if (ResponseEntity.class.equals(type.resolve())) {
            type = type.getGeneric(0);
        }
        return ApiResponse.class.equals(type.resolve());
    }

    @SuppressWarnings("unused")
    static class Offender {
        @GetMapping("/a") String rawDto() { return "x"; }
        @GetMapping("/b") List<String> list() { return List.of(); }
        @GetMapping("/c") Page<String> springPage() { return Page.empty(); }
        @PostMapping("/d") void nothing() {}
        @GetMapping("/e") ResponseEntity<String> looseEntity() { return ResponseEntity.ok("x"); }
    }

    @SuppressWarnings("unused")
    static class Compliant {
        @GetMapping("/a") ApiResponse<String> envelope() { return ApiResponse.ok("x"); }
        @GetMapping("/b") ResponseEntity<ApiResponse<Void>> entity() { return ResponseEntity.ok(ApiResponse.empty()); }
    }
}
