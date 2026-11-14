package co.brandon.bolsatrabajo.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import co.brandon.bolsatrabajo.common.error.ApiErrorAssertions;
import co.brandon.bolsatrabajo.common.error.ErrorCode;

import co.brandon.bolsatrabajo.auth.application.PhoneVerificationSender;
import co.brandon.bolsatrabajo.auth.application.PhoneVerificationService;
import co.brandon.bolsatrabajo.auth.domain.VerificationCode;
import co.brandon.bolsatrabajo.auth.domain.VerificationPurpose;
import co.brandon.bolsatrabajo.auth.persistence.VerificationCodeRepository;

@ExtendWith(MockitoExtension.class)
class PhoneVerificationServiceTest {
    private static final Instant NOW = Instant.parse("2026-10-20T12:00:00Z");

    @Mock private VerificationCodeRepository repository;
    @Mock private PhoneVerificationSender sender;
    private PhoneVerificationService service;

    @BeforeEach
    void setUp() {
        service = new PhoneVerificationService(repository, sender,
                Clock.fixed(NOW, ZoneOffset.UTC), java.time.Duration.ofMinutes(10));
    }

    @Test
    void sendsSixDigitCodeAndStoresOnlyItsHash() {
        when(repository.findByPhoneAndPurpose("+573001234567", VerificationPurpose.PHONE_VERIFICATION))
                .thenReturn(Optional.empty());

        service.issue("+573001234567", VerificationPurpose.PHONE_VERIFICATION);

        ArgumentCaptor<VerificationCode> saved = ArgumentCaptor.forClass(VerificationCode.class);
        verify(repository).save(saved.capture());
        ArgumentCaptor<String> sentCode = ArgumentCaptor.forClass(String.class);
        verify(sender).send(org.mockito.ArgumentMatchers.eq("+573001234567"), sentCode.capture());
        assertThat(sentCode.getValue()).matches("\\d{6}");
        assertThat(saved.getValue().getCodeHash()).hasSize(64).isNotEqualTo(sentCode.getValue());
        assertThat(saved.getValue().getSendCount()).isEqualTo(1);
    }

    @Test
    void validCodeIsConsumedAndInvalidCodeCountsAnAttempt() throws Exception {
        String expectedHash = hash("123456");
        VerificationCode saved = new VerificationCode("+573001234567",
                VerificationPurpose.PHONE_VERIFICATION, expectedHash, NOW, NOW.plusSeconds(600));
        when(repository.findByPhoneAndPurpose("+573001234567", VerificationPurpose.PHONE_VERIFICATION))
                .thenReturn(Optional.of(saved));

        assertThatThrownBy(() -> service.verify("+573001234567", VerificationPurpose.PHONE_VERIFICATION, "000000"))
                .satisfies(ApiErrorAssertions.code(ErrorCode.VERIFICATION_CODE_INVALID));
        assertThat(saved.getAttemptCount()).isEqualTo(1);
        service.verify("+573001234567", VerificationPurpose.PHONE_VERIFICATION, "123456");
        verify(repository).delete(saved);
    }

    @Test
    void resendLimitRejectsRequestsWithoutSendingAnotherCode() {
        VerificationCode saved = new VerificationCode("+573001234567",
                VerificationPurpose.PHONE_VERIFICATION, hashUnchecked("123456"), NOW.minusSeconds(600), NOW.plusSeconds(600));
        saved.resend(hashUnchecked("234567"), NOW.minusSeconds(180), NOW.plusSeconds(600));
        saved.resend(hashUnchecked("345678"), NOW.minusSeconds(120), NOW.plusSeconds(600));
        when(repository.findByPhoneAndPurpose("+573001234567", VerificationPurpose.PHONE_VERIFICATION))
                .thenReturn(Optional.of(saved));

        assertThatThrownBy(() -> service.issue("+573001234567", VerificationPurpose.PHONE_VERIFICATION))
                .satisfies(ApiErrorAssertions.code(ErrorCode.VERIFICATION_RESEND_LIMIT));
        verify(sender, never()).send(any(), any());
    }

    private static String hash(String value) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8)));
    }

    private static String hashUnchecked(String value) {
        try { return hash(value); } catch (Exception exception) { throw new IllegalStateException(exception); }
    }
}
