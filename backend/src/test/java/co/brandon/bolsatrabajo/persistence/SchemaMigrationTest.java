package co.brandon.bolsatrabajo.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Base64;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationState;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import co.brandon.bolsatrabajo.auth.application.PhoneVerificationSender;

/**
 * Arranca la aplicación completa sobre un PostgreSQL vacío con un perfil distinto de {@code local}:
 * Flyway aplica todas las migraciones y Hibernate ({@code ddl-auto=validate}) comprueba que cada
 * entidad coincide con el esquema resultante. Falla si una entidad cambia sin su migración.
 */
@SpringBootTest
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class SchemaMigrationTest {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16-alpine");

    @Autowired private Flyway flyway;

    @DynamicPropertySource
    static void ephemeralJwtKeys(DynamicPropertyRegistry registry) throws IOException, NoSuchAlgorithmException {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair keyPair = generator.generateKeyPair();
        Path directory = Files.createTempDirectory("schema-migration-test-keys");
        directory.toFile().deleteOnExit();
        Path privateKey = writePem(directory.resolve("private_key.pem"), "PRIVATE KEY", keyPair.getPrivate().getEncoded());
        Path publicKey = writePem(directory.resolve("public_key.pem"), "PUBLIC KEY", keyPair.getPublic().getEncoded());
        registry.add("security.jwt.private-key-location", () -> privateKey.toUri().toString());
        registry.add("security.jwt.public-key-location", () -> publicKey.toUri().toString());
    }

    @Test
    void migrationsBuildTheSchemaThatTheEntitiesExpect() {
        MigrationInfo[] applied = flyway.info().applied();

        assertThat(applied).isNotEmpty();
        assertThat(applied[0].getVersion().getVersion()).isEqualTo("1");
        assertThat(Arrays.stream(applied).map(MigrationInfo::getState))
                .allMatch(state -> state == MigrationState.SUCCESS);
        assertThat(flyway.info().pending()).isEmpty();
    }

    private static Path writePem(Path path, String type, byte[] encoded) throws IOException {
        String body = Base64.getMimeEncoder(64, new byte[] {'\n'}).encodeToString(encoded);
        Files.writeString(path, "-----BEGIN " + type + "-----\n" + body + "\n-----END " + type + "-----\n");
        path.toFile().deleteOnExit();
        return path;
    }

    @TestConfiguration
    static class NoSmsConfig {
        @Bean
        PhoneVerificationSender phoneVerificationSender() {
            return (phone, code) -> { };
        }
    }
}
