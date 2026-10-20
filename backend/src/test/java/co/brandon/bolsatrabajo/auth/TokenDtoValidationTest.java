package co.brandon.bolsatrabajo.auth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import co.brandon.bolsatrabajo.auth.dto.RefreshTokenRequest;
import co.brandon.bolsatrabajo.auth.dto.RegisterAccountRequest;
import co.brandon.bolsatrabajo.auth.dto.VerifyPhoneRequest;
import jakarta.validation.Validation;

class TokenDtoValidationTest {
    @Test
    void refreshRequestRequiresANonBlankTokenWithinTheExpectedLimit() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();

            assertThat(validator.validate(new RefreshTokenRequest("valid-token"))).isEmpty();
            assertThat(validator.validate(new RefreshTokenRequest(" "))).isNotEmpty();
            assertThat(validator.validate(new RefreshTokenRequest("x".repeat(257)))).isNotEmpty();
        }
    }

    @Test
    void registrationAndVerificationDtosRejectMalformedInput() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();

            assertThat(validator.validate(new RegisterAccountRequest(
                    "Ana Torres", "+573001234567", "long-and-strong-password", true))).isEmpty();
            assertThat(validator.validate(new RegisterAccountRequest("A", "3001234567", "short", false))).hasSize(3);
            assertThat(validator.validate(new VerifyPhoneRequest("+573001234567", "123456"))).isEmpty();
            assertThat(validator.validate(new VerifyPhoneRequest("invalid", "123"))).hasSize(2);
        }
    }
}
