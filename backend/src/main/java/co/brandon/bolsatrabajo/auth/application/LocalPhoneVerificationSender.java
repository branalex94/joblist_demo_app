package co.brandon.bolsatrabajo.auth.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("local")
public class LocalPhoneVerificationSender implements PhoneVerificationSender {
    private static final Logger log = LoggerFactory.getLogger(LocalPhoneVerificationSender.class);

    @Override
    public void send(String phone, String code) {
        log.debug("Local verification code for {}: {}", phone, code);
    }
}
