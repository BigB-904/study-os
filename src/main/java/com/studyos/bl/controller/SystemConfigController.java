package com.studyos.bl.controller;

import com.studyos.bl.interfaces.IDatabaseConfigService;
import com.studyos.bl.interfaces.IStudyRepository;
import com.studyos.bl.interfaces.ITokenEncryptionService;
import com.studyos.bl.model.DatabaseConfig;
import com.studyos.bl.model.DatabaseConnectionStatus;

public class SystemConfigController {
    private final IDatabaseConfigService databaseConfigService;
    private final ITokenEncryptionService encryptionService;
    private final IStudyRepository repository;
    private final StudyEventBus eventBus;

    public SystemConfigController(IDatabaseConfigService databaseConfigService,
                                  ITokenEncryptionService encryptionService,
                                  IStudyRepository repository,
                                  StudyEventBus eventBus) {
        this.databaseConfigService = databaseConfigService;
        this.encryptionService = encryptionService;
        this.repository = repository;
        this.eventBus = eventBus;
    }

    public DatabaseConfig getActiveDatabaseConfig() {
        DatabaseConfig active = databaseConfigService.getActiveConfig();
        return active != null ? active : DatabaseConfig.defaultEmbedded();
    }

    public String getDecryptedSavedPassword() {
        DatabaseConfig active = getActiveDatabaseConfig();
        return encryptionService.decrypt(active.getEncryptedPassword());
    }

    public DatabaseConnectionStatus testConnection(DatabaseConfig candidateConfig, String rawPassword) {
        validateDatabaseConfig(candidateConfig);
        return databaseConfigService.testConnection(candidateConfig, rawPassword);
    }

    public DatabaseConnectionStatus applyDatabaseConfig(DatabaseConfig candidateConfig, String rawPassword) {
        validateDatabaseConfig(candidateConfig);
        DatabaseConnectionStatus testResult = databaseConfigService.testConnection(candidateConfig, rawPassword);
        if (!testResult.isConnected()) {
            return testResult;
        }
        databaseConfigService.applyAndSaveConfiguration(candidateConfig, rawPassword);
        if (candidateConfig.isEmbeddedOracleMode() && testResult.getDetectedTables() < testResult.getExpectedTables()) {
            databaseConfigService.initializeAndSeedSchema(repository);
            testResult = databaseConfigService.testConnection(candidateConfig, rawPassword);
        }
        eventBus.notifyDatabaseStatusChanged(databaseConfigService.getActiveStatusBadge(), true);
        eventBus.notifyAcademicDataChanged();
        return testResult;
    }

    public int initializeDatabaseSchema() {
        databaseConfigService.initializeAndSeedSchema(repository);
        eventBus.notifyDatabaseStatusChanged(databaseConfigService.getActiveStatusBadge(), true);
        eventBus.notifyAcademicDataChanged();
        return databaseConfigService.getRequiredTableCount();
    }

    public String getDatabaseStatusBadge() {
        return databaseConfigService.getActiveStatusBadge();
    }

    public boolean isDatabaseHealthy() {
        return databaseConfigService.isPoolHealthy();
    }

    private void validateDatabaseConfig(DatabaseConfig config) {
        if (config == null) {
            throw new IllegalArgumentException("Database configuration is required.");
        }
        if (!config.isEmbeddedOracleMode()) {
            if (config.getHost() == null || config.getHost().isBlank()) {
                throw new IllegalArgumentException("Oracle host cannot be blank.");
            }
            if (config.getPort() <= 0 || config.getPort() > 65535) {
                throw new IllegalArgumentException("Port must be between 1 and 65535.");
            }
            if (config.getServiceNameOrSid() == null || config.getServiceNameOrSid().isBlank()) {
                throw new IllegalArgumentException("Oracle SID or Service Name cannot be blank.");
            }
            if (config.getUsername() == null || config.getUsername().isBlank()) {
                throw new IllegalArgumentException("Database username cannot be blank.");
            }
        }
    }
}
