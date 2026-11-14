package co.brandon.bolsatrabajo.auth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import co.brandon.bolsatrabajo.auth.application.LoggingPhoneVerificationSender;

@ExtendWith(OutputCaptureExtension.class)
class LoggingPhoneVerificationSenderTest {
    private final LoggingPhoneVerificationSender sender = new LoggingPhoneVerificationSender();

    @Test
    void writesPrefixPhoneAndCodeAtInfoLevel(CapturedOutput output) {
        sender.send("+573001234567", "042917");

        assertThat(output.getOut()).contains("INFO")
                .contains("VERIFICATION_CODE phone=+573001234567 code=042917");
    }

    @Test
    void writesNothingBeyondPhoneAndCode(CapturedOutput output) {
        sender.send("+573001234567", "042917");

        String line = output.getOut().lines().filter(l -> l.contains("VERIFICATION_CODE")).findFirst().orElseThrow();
        String message = line.substring(line.indexOf("VERIFICATION_CODE"));
        assertThat(message).isEqualTo("VERIFICATION_CODE phone=+573001234567 code=042917");
    }
}
