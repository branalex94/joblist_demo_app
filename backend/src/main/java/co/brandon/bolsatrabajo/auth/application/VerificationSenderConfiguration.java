package co.brandon.bolsatrabajo.auth.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

/**
 * Elige el canal de entrega de códigos según {@code app.verification.sender}.
 * Fuera del perfil {@code local} la propiedad es obligatoria: el servicio no inicia sin ella.
 */
@Configuration
public class VerificationSenderConfiguration {
    public static final String PROPERTY = "app.verification.sender";
    public static final String ENV_VARIABLE = "APP_VERIFICATION_SENDER";
    public static final String CHANNEL_LOG = "log";

    private static final Logger log = LoggerFactory.getLogger(VerificationSenderConfiguration.class);

    @Bean
    PhoneVerificationSender phoneVerificationSender(Environment environment) {
        return create(environment.getProperty(PROPERTY), environment.acceptsProfiles(Profiles.of("local")));
    }

    public static PhoneVerificationSender create(String channel, boolean localProfile) {
        if (channel == null || channel.isBlank()) {
            throw new IllegalStateException("No hay canal de entrega de códigos de verificación. "
                    + "Define " + ENV_VARIABLE + " (propiedad " + PROPERTY + "). Valores admitidos: "
                    + CHANNEL_LOG + " (provisional: escribe los códigos en el log para entrega manual).");
        }
        if (CHANNEL_LOG.equals(channel.trim())) {
            if (!localProfile) {
                log.warn("Canal de verificación provisional '{}' activo: los códigos se escriben en el log "
                        + "(prefijo {}) y NO se entregan automáticamente al usuario.",
                        CHANNEL_LOG, LoggingPhoneVerificationSender.LOG_PREFIX);
            }
            return new LoggingPhoneVerificationSender();
        }
        throw new IllegalStateException("Canal de entrega de códigos no soportado: '" + channel.trim() + "' ("
                + ENV_VARIABLE + "). Valores admitidos: " + CHANNEL_LOG + ".");
    }
}
