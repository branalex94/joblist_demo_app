package co.brandon.bolsatrabajo.contact;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Arma el enlace {@code wa.me} para escribir a un teléfono, con un mensaje prellenado que nombra la oferta. */
@Component
public class WhatsAppLinkBuilder {
    private static final int NATIONAL_NUMBER_DIGITS = 10;

    private final String defaultCountryCode;
    private final String messageTemplate;

    public WhatsAppLinkBuilder(@Value("${app.contact.default-country-code:57}") String defaultCountryCode,
            @Value("${app.contact.whatsapp-message:Hola, te contacto por la oferta \"{title}\"}") String messageTemplate) {
        this.defaultCountryCode = defaultCountryCode;
        this.messageTemplate = messageTemplate;
    }

    public String link(String phone, String offerTitle) {
        return linkWithText(phone, messageTemplate.replace("{title}", offerTitle));
    }

    /** Enlace con un mensaje prellenado propio, para quien escribe por un motivo que no es una oferta (moderación). */
    public String linkWithText(String phone, String message) {
        return "https://wa.me/" + internationalDigits(phone) + "?text="
                + URLEncoder.encode(message, StandardCharsets.UTF_8).replace("+", "%20");
    }

    /** Dígitos E.164 sin {@code +}: con {@code +} o con más de 10 dígitos se usa tal cual; si no, se antepone el indicativo. */
    String internationalDigits(String phone) {
        String digits = phone.replaceAll("\\D", "");
        if (phone.trim().startsWith("+") || digits.length() > NATIONAL_NUMBER_DIGITS) {
            return digits;
        }
        return defaultCountryCode + digits;
    }
}
