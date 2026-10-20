package co.brandon.bolsatrabajo.auth.application;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import co.brandon.bolsatrabajo.auth.domain.VerificationCode;
import co.brandon.bolsatrabajo.auth.domain.VerificationPurpose;
import co.brandon.bolsatrabajo.auth.persistence.VerificationCodeRepository;

@Service
public class PhoneVerificationService {
    private static final int MAX_ATTEMPTS = 5;
    private static final int MAX_SENDS_PER_WINDOW = 3;
    private static final Duration RESEND_DELAY = Duration.ofSeconds(60);
    private static final Duration SEND_WINDOW = Duration.ofMinutes(15);

    private final VerificationCodeRepository repository;
    private final PhoneVerificationSender sender;
    private final Clock clock;
    private final Duration codeTtl;
    private final SecureRandom random = new SecureRandom();

    public PhoneVerificationService(VerificationCodeRepository repository, PhoneVerificationSender sender,
            Clock clock, @Value("${security.verification.code-ttl:PT10M}") Duration codeTtl) {
        this.repository = repository;
        this.sender = sender;
        this.clock = clock;
        this.codeTtl = codeTtl;
    }

    @Transactional
    public void issue(String phone, VerificationPurpose purpose) {
        Instant now = clock.instant();
        String rawCode = "%06d".formatted(random.nextInt(1_000_000));
        VerificationCode current = repository.findByPhoneAndPurpose(phone, purpose).orElse(null);
        if (current == null) {
            current = new VerificationCode(phone, purpose, hash(rawCode), now, now.plus(codeTtl));
        } else {
            if (current.getLastSentAt().plus(RESEND_DELAY).isAfter(now)) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Wait before requesting another code");
            }
            if (current.isWithinResendWindow(now) && current.getSendCount() >= MAX_SENDS_PER_WINDOW) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Verification code resend limit reached");
            }
            current.resend(hash(rawCode), now, now.plus(codeTtl));
        }
        repository.save(current);
        sender.send(phone, rawCode);
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public void verify(String phone, VerificationPurpose purpose, String rawCode) {
        VerificationCode code = repository.findByPhoneAndPurpose(phone, purpose)
                .orElseThrow(PhoneVerificationService::invalidCode);
        Instant now = clock.instant();
        if (!code.getExpiresAt().isAfter(now) || code.getAttemptCount() >= MAX_ATTEMPTS) {
            throw invalidCode();
        }

        code.countAttempt();
        repository.save(code);
        if (!MessageDigest.isEqual(hash(rawCode).getBytes(StandardCharsets.US_ASCII),
                code.getCodeHash().getBytes(StandardCharsets.US_ASCII))) {
            throw invalidCode();
        }
        repository.delete(code);
    }

    private static ResponseStatusException invalidCode() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Verification code is invalid or expired");
    }

    private static String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
