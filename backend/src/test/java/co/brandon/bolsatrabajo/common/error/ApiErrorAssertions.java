package co.brandon.bolsatrabajo.common.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.function.Consumer;

/** Aserciones compartidas para comprobar que un servicio lanza el error de negocio esperado. */
public final class ApiErrorAssertions {
    private ApiErrorAssertions() {}

    /** Verifica que la excepción es una {@link ApiException} con el código del catálogo indicado. */
    public static Consumer<Throwable> code(ErrorCode expected) {
        return throwable -> {
            assertThat(throwable).isInstanceOf(ApiException.class);
            ApiException exception = (ApiException) throwable;
            assertThat(exception.errorCode()).isEqualTo(expected);
            assertThat(exception.getMessage()).isNotBlank();
        };
    }
}
