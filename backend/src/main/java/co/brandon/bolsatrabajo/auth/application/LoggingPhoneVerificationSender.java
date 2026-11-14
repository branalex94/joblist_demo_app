package co.brandon.bolsatrabajo.auth.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Canal provisional: escribe el código en el log para que un operador lo entregue a mano.
 * Se selecciona con {@code app.verification.sender=log}; ver {@link VerificationSenderConfiguration}.
 */
public class LoggingPhoneVerificationSender implements PhoneVerificationSender {
    public static final String LOG_PREFIX = "VERIFICATION_CODE";

    private static final Logger log = LoggerFactory.getLogger(LoggingPhoneVerificationSender.class);

    @Override
    public void send(String phone, String code) {
        log.info("{} phone={} code={}", LOG_PREFIX, phone, code);
    }
}
