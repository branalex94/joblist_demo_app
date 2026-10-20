package co.brandon.bolsatrabajo.security;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.util.Base64;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration
@Profile("local")
public class LocalRsaKeyConfig {

    @Bean
    KeyPair localJwtKeyPair() throws Exception {
        Path keyDirectory = Path.of(".local-keys");
        Path privatePath = keyDirectory.resolve("private_key.pem");
        Path publicPath = keyDirectory.resolve("public_key.pem");

        if (Files.exists(privatePath) && Files.exists(publicPath)) {
            return new KeyPair(readPublicKey(publicPath), readPrivateKey(privatePath));
        }

        Files.createDirectories(keyDirectory);
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair keyPair = generator.generateKeyPair();
        Files.writeString(privatePath, pem("PRIVATE KEY", keyPair.getPrivate().getEncoded()));
        Files.writeString(publicPath, pem("PUBLIC KEY", keyPair.getPublic().getEncoded()));
        return keyPair;
    }

    @Bean
    PrivateKey privateKey(KeyPair localJwtKeyPair) {
        return localJwtKeyPair.getPrivate();
    }

    @Bean
    PublicKey publicKey(KeyPair localJwtKeyPair) {
        return localJwtKeyPair.getPublic();
    }

    private static String pem(String type, byte[] encoded) {
        String body = Base64.getMimeEncoder(64, new byte[] {'\n'}).encodeToString(encoded);
        return "-----BEGIN " + type + "-----\n" + body + "\n-----END " + type + "-----\n";
    }

    private static PrivateKey readPrivateKey(Path path) throws Exception {
        String pem = Files.readString(path).replaceAll("-----[^-]+-----|\\s", "");
        byte[] encoded = Base64.getDecoder().decode(pem);
        return java.security.KeyFactory.getInstance("RSA")
                .generatePrivate(new java.security.spec.PKCS8EncodedKeySpec(encoded));
    }

    private static PublicKey readPublicKey(Path path) throws Exception {
        String pem = Files.readString(path).replaceAll("-----[^-]+-----|\\s", "");
        byte[] encoded = Base64.getDecoder().decode(pem);
        return java.security.KeyFactory.getInstance("RSA")
                .generatePublic(new java.security.spec.X509EncodedKeySpec(encoded));
    }
}
