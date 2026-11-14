package co.brandon.bolsatrabajo;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Base de las pruebas de integración: arranca la aplicación completa sobre un PostgreSQL 16 vacío con un
 * perfil distinto de {@code local}, de modo que Flyway crea el esquema real y Hibernate lo valida.
 *
 * <p>El contenedor es un singleton compartido por todas las subclases: Spring reutiliza el contexto entre
 * clases con la misma configuración, y un contenedor reiniciado por clase dejaría ese contexto apuntando a
 * un puerto que ya no existe. Las pruebas se omiten sin Docker. Como el contexto y la base se comparten,
 * cada prueba debe usar datos propios y limpiarlos.
 */
@SpringBootTest
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
public abstract class PostgresIntegrationTest {
    protected static final PostgreSQLContainer POSTGRES;

    static {
        POSTGRES = new PostgreSQLContainer("postgres:16-alpine");
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void integrationProperties(DynamicPropertyRegistry registry) throws IOException, NoSuchAlgorithmException {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);

        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair keyPair = generator.generateKeyPair();
        Path directory = Files.createTempDirectory("integration-test-keys");
        directory.toFile().deleteOnExit();
        Path privateKey = writePem(directory.resolve("private_key.pem"), "PRIVATE KEY", keyPair.getPrivate().getEncoded());
        Path publicKey = writePem(directory.resolve("public_key.pem"), "PUBLIC KEY", keyPair.getPublic().getEncoded());
        registry.add("security.jwt.private-key-location", () -> privateKey.toUri().toString());
        registry.add("security.jwt.public-key-location", () -> publicKey.toUri().toString());
        registry.add("app.verification.sender", () -> "log");
    }

    private static Path writePem(Path path, String type, byte[] encoded) throws IOException {
        String body = Base64.getMimeEncoder(64, new byte[] {'\n'}).encodeToString(encoded);
        Files.writeString(path, "-----BEGIN " + type + "-----\n" + body + "\n-----END " + type + "-----\n");
        path.toFile().deleteOnExit();
        return path;
    }
}
