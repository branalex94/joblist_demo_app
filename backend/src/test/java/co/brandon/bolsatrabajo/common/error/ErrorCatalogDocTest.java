package co.brandon.bolsatrabajo.common.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/** El catálogo documentado en {@code docs/api.md} debe coincidir con {@link ErrorCode}. */
class ErrorCatalogDocTest {
    private static final Pattern ROW = Pattern.compile("^\\| `([A-Z][A-Z0-9_]*)` \\| (\\d{3}) \\|", Pattern.MULTILINE);

    @Test
    void everyErrorCodeIsDocumentedWithItsStatusAndNothingElseIs() throws IOException {
        Path doc = Path.of("..", "docs", "api.md");
        assertThat(doc).isRegularFile();
        String text = Files.readString(doc, StandardCharsets.UTF_8);
        String catalog = text.substring(text.indexOf("### Catálogo de códigos"), text.indexOf("## Paginación y orden"));

        Set<String> documented = new HashSet<>();
        Matcher matcher = ROW.matcher(catalog);
        while (matcher.find()) {
            documented.add(matcher.group(1));
            ErrorCode code = ErrorCode.valueOf(matcher.group(1));
            assertThat(Integer.parseInt(matcher.group(2))).as(code.name()).isEqualTo(code.status().value());
        }

        List<String> expected = Arrays.stream(ErrorCode.values()).map(Enum::name).toList();
        assertThat(documented).containsExactlyInAnyOrderElementsOf(expected);
    }
}
