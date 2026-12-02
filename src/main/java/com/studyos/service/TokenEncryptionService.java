package com.studyos.service;

import com.studyos.bl.interfaces.ITokenEncryptionService;
import com.studyos.bl.model.DatabaseConfig;
import com.studyos.bl.model.GoogleAuthToken;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Properties;

public class TokenEncryptionService implements ITokenEncryptionService {
    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int KEY_BITS = 256;
    private static final int GCM_IV_BYTES = 12;
    private static final int GCM_TAG_BITS = 128;

    private final Path dataDir;
    private final Path keyFile;
    private final Path googleTokenFile;
    private final Path dbConfigFile;
    private final SecretKey secretKey;

    public TokenEncryptionService() {
        this(Paths.get("./studyos_data"));
    }

    public TokenEncryptionService(Path dataDir) {
        this.dataDir = dataDir;
        this.keyFile = dataDir.resolve(".studyos_aes256.key");
        this.googleTokenFile = dataDir.resolve("google_oauth.properties");
        this.dbConfigFile = dataDir.resolve("db_config.properties");
        this.secretKey = loadOrCreateSecretKey();
    }

    private SecretKey loadOrCreateSecretKey() {
        try {
            Files.createDirectories(dataDir);
            if (Files.exists(keyFile)) {
                String encoded = Files.readString(keyFile, StandardCharsets.UTF_8).trim();
                byte[] keyBytes = Base64.getDecoder().decode(encoded);
                if (keyBytes.length == KEY_BITS / 8) {
                    return new SecretKeySpec(keyBytes, "AES");
                }
            }
            KeyGenerator generator = KeyGenerator.getInstance("AES");
            generator.init(KEY_BITS, new SecureRandom());
            SecretKey generated = generator.generateKey();
            String encoded = Base64.getEncoder().encodeToString(generated.getEncoded());
            Files.writeString(keyFile, encoded, StandardCharsets.UTF_8);
            return generated;
        } catch (IOException | GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to initialize AES-256 encryption key.", ex);
        }
    }

    @Override
    public String encrypt(String plainText) {
        if (plainText == null || plainText.isEmpty()) {
            return "";
        }
        try {
            byte[] iv = new byte[GCM_IV_BYTES];
            new SecureRandom().nextBytes(iv);
            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] cipherBytes = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));

            byte[] combined = new byte[iv.length + cipherBytes.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(cipherBytes, 0, combined, iv.length, cipherBytes.length);
            return Base64.getEncoder().encodeToString(combined);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("AES-256 encryption failed.", ex);
        }
    }

    @Override
    public String decrypt(String encryptedBase64) {
        if (encryptedBase64 == null || encryptedBase64.isBlank()) {
            return "";
        }
        try {
            byte[] combined = Base64.getDecoder().decode(encryptedBase64.trim());
            if (combined.length <= GCM_IV_BYTES) {
                return "";
            }
            byte[] iv = new byte[GCM_IV_BYTES];
            byte[] cipherBytes = new byte[combined.length - GCM_IV_BYTES];
            System.arraycopy(combined, 0, iv, 0, GCM_IV_BYTES);
            System.arraycopy(combined, GCM_IV_BYTES, cipherBytes, 0, cipherBytes.length);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.DECRYPT_MODE, secretKey, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] plainBytes = cipher.doFinal(cipherBytes);
            return new String(plainBytes, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            return "";
        }
    }

    @Override
    public void saveGoogleToken(GoogleAuthToken token) {
        if (token == null) {
            return;
        }
        try {
            Files.createDirectories(dataDir);
            Properties props = new Properties();
            props.setProperty("tokenId", token.getTokenId() != null ? token.getTokenId() : "tok-default");
            props.setProperty("accountEmail", token.getAccountEmail() != null ? token.getAccountEmail() : "");
            props.setProperty("accessToken", encrypt(token.getAccessToken()));
            props.setProperty("encryptedRefreshToken", token.getEncryptedRefreshToken() != null ? token.getEncryptedRefreshToken() : "");
            if (token.getExpiresAt() != null) {
                props.setProperty("expiresAt", token.getExpiresAt().toString());
            }
            try (OutputStream out = Files.newOutputStream(googleTokenFile)) {
                props.store(out, "Study OS Encrypted Google OAuth Token");
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to persist Google auth token.", ex);
        }
    }

    @Override
    public GoogleAuthToken loadGoogleToken() {
        if (!Files.exists(googleTokenFile)) {
            return null;
        }
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(googleTokenFile)) {
            props.load(in);
            String tokenId = props.getProperty("tokenId", "tok-default");
            String email = props.getProperty("accountEmail", "");
            String accessToken = decrypt(props.getProperty("accessToken", ""));
            String encryptedRefresh = props.getProperty("encryptedRefreshToken", "");
            String expiresRaw = props.getProperty("expiresAt", "");
            LocalDateTime expiresAt = expiresRaw.isBlank() ? null : LocalDateTime.parse(expiresRaw);
            if (email.isBlank() || accessToken.isBlank() || encryptedRefresh.isBlank()) {
                return null;
            }
            return new GoogleAuthToken(tokenId, email, accessToken, encryptedRefresh, expiresAt);
        } catch (Exception ex) {
            return null;
        }
    }

    @Override
    public void clearGoogleToken() {
        try {
            Files.deleteIfExists(googleTokenFile);
        } catch (IOException ignored) {
        }
    }

    @Override
    public void saveDatabaseConfig(DatabaseConfig config) {
        saveDatabaseConfig(config, null);
    }

    @Override
    public void saveDatabaseConfig(DatabaseConfig config, String rawPassword) {
        try {
            Files.createDirectories(dataDir);
            String encryptedPwd = (rawPassword != null && !rawPassword.isEmpty())
                    ? encrypt(rawPassword)
                    : (config.getEncryptedPassword() != null ? config.getEncryptedPassword() : "");
            config.setEncryptedPassword(encryptedPwd);

            Properties props = new Properties();
            props.setProperty("embeddedOracleMode", Boolean.toString(config.isEmbeddedOracleMode()));
            props.setProperty("host", config.getHost() != null ? config.getHost() : "localhost");
            props.setProperty("port", Integer.toString(config.getPort() > 0 ? config.getPort() : 1521));
            props.setProperty("serviceNameOrSid", config.getServiceNameOrSid() != null ? config.getServiceNameOrSid() : "XE");
            props.setProperty("username", config.getUsername() != null ? config.getUsername() : "sa");
            props.setProperty("encryptedPassword", encryptedPwd);

            try (OutputStream out = Files.newOutputStream(dbConfigFile)) {
                props.store(out, "Study OS AES-256 Encrypted Database Configuration");
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to save db_config.properties.", ex);
        }
    }

    @Override
    public DatabaseConfig loadDatabaseConfig() {
        if (!Files.exists(dbConfigFile)) {
            return DatabaseConfig.defaultEmbedded();
        }
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(dbConfigFile)) {
            props.load(in);
            boolean embedded = Boolean.parseBoolean(props.getProperty("embeddedOracleMode", "true"));
            String host = props.getProperty("host", "localhost");
            int port = Integer.parseInt(props.getProperty("port", "1521"));
            String sid = props.getProperty("serviceNameOrSid", "XE");
            String user = props.getProperty("username", embedded ? "sa" : "system");
            String encryptedPwd = props.getProperty("encryptedPassword", "");
            return new DatabaseConfig(host, port, sid, user, encryptedPwd, embedded);
        } catch (Exception ex) {
            return DatabaseConfig.defaultEmbedded();
        }
    }
}
