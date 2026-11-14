package co.brandon.bolsatrabajo.common.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * Guarda del contrato: los errores de negocio se lanzan con {@link ApiException} y un código del catálogo.
 * {@code ResponseStatusException} produciría una razón sin {@code code} estable, así que no debe reaparecer.
 */
class NoResponseStatusExceptionTest {
    @Test
    void productionCodeDoesNotUseResponseStatusException() throws IOException {
        Path root = Path.of("src", "main", "java");
        assertThat(root).isDirectory();

        try (Stream<Path> files = Files.walk(root)) {
            List<Path> offenders = files.filter(path -> path.toString().endsWith(".java"))
                    .filter(path -> contains(path, "ResponseStatusException"))
                    .toList();

            assertThat(offenders).as("Usa ApiException con un ErrorCode en lugar de ResponseStatusException").isEmpty();
        }
    }

    private static boolean contains(Path path, String text) {
        try {
            return Files.readString(path).contains(text);
        } catch (IOException exception) {
            throw new IllegalStateException(path.toString(), exception);
        }
    }
}
