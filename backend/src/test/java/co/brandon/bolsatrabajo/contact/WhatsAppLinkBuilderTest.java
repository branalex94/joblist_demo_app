package co.brandon.bolsatrabajo.contact;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class WhatsAppLinkBuilderTest {
    private final WhatsAppLinkBuilder builder = new WhatsAppLinkBuilder("57", "Hola, te contacto por \"{title}\"");

    @Test
    void usesAnInternationalPhoneAsIsWithoutThePlus() {
        assertThat(builder.link("+573001234567", "Auxiliar")).startsWith("https://wa.me/573001234567?text=");
    }

    @Test
    void prependsTheDefaultCountryCodeToATenDigitNationalPhone() {
        assertThat(builder.link("3001234567", "Auxiliar")).startsWith("https://wa.me/573001234567?text=");
    }

    @Test
    void ignoresSpacesAndDashesAndKeepsALongPhoneWithoutPlusAsIs() {
        assertThat(builder.link("300 123-4567", "Auxiliar")).startsWith("https://wa.me/573001234567?text=");
        assertThat(builder.link("573001234567", "Auxiliar")).startsWith("https://wa.me/573001234567?text=");
    }

    @Test
    void encodesTheMessageWithTheOfferTitleEvenWithAccentsQuotesAndAmpersands() {
        String link = builder.link("+573001234567", "Cajero & \"Atención\" 100%");

        assertThat(link).endsWith("?text=Hola%2C%20te%20contacto%20por%20%22Cajero%20%26%20%22Atenci%C3%B3n%22%20100%25%22");
        assertThat(link).doesNotContain(" ").doesNotContain("+");
    }

    @Test
    void linksWithAFreeTextMessageForAnyPhoneFormat() {
        assertThat(builder.linkWithText("+573001234567", "Hola, somos moderación"))
                .isEqualTo("https://wa.me/573001234567?text=Hola%2C%20somos%20moderaci%C3%B3n");
        assertThat(builder.linkWithText("3001234567", "Hola")).startsWith("https://wa.me/573001234567?text=");
        assertThat(builder.linkWithText("300 123-4567", "Hola")).startsWith("https://wa.me/573001234567?text=");
    }
}
