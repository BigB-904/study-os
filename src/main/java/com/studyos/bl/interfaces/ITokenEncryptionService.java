package com.studyos.bl.interfaces;

import com.studyos.bl.model.DatabaseConfig;
import com.studyos.bl.model.GoogleAuthToken;

public interface ITokenEncryptionService {

    String encrypt(String plainText);

    String decrypt(String encryptedBase64);

    void saveGoogleToken(GoogleAuthToken token);

    GoogleAuthToken loadGoogleToken();

    void clearGoogleToken();

    void saveDatabaseConfig(DatabaseConfig config);

    void saveDatabaseConfig(DatabaseConfig config, String rawPassword);

    DatabaseConfig loadDatabaseConfig();
}
