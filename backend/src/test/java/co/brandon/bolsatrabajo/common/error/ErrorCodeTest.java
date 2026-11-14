package co.brandon.bolsatrabajo.common.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

class ErrorCodeTest {
    private static final Pattern UPPER_SNAKE = Pattern.compile("[A-Z][A-Z0-9]*(_[A-Z0-9]+)*");

    @Test
    void everyCodeHasStatusAndMessage() {
        for (ErrorCode code : ErrorCode.values()) {
            assertThat(code.status()).as(code.name()).isNotNull();
            assertThat(code.defaultMessage()).as(code.name()).isNotBlank();
        }
    }

    @Test
    void codesAreUniqueAndUpperSnakeCase() {
        assertThat(Arrays.stream(ErrorCode.values()).map(Enum::name))
                .doesNotHaveDuplicates()
                .allMatch(name -> UPPER_SNAKE.matcher(name).matches());
    }

    @Test
    void messagesDoNotLeakInternalDetails() {
        for (ErrorCode code : ErrorCode.values()) {
            assertThat(code.defaultMessage()).doesNotContain("Exception", "org.springframework", "SQL");
        }
    }
}
