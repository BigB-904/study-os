package com.studyos.db;

import com.studyos.bl.interfaces.IDatabaseConfigService;
import com.studyos.bl.interfaces.IStudyRepository;
import com.studyos.bl.model.DatabaseConfig;
import com.studyos.bl.model.DatabaseConnectionStatus;

public class OracleDatabaseConfigService implements IDatabaseConfigService {
    private final OracleDBConnectionManager connectionManager;
    private final SchemaInitializer schemaInitializer;

    public OracleDatabaseConfigService(OracleDBConnectionManager connectionManager,
                                       SchemaInitializer schemaInitializer) {
        this.connectionManager = connectionManager;
        this.schemaInitializer = schemaInitializer;
    }

    @Override
    public DatabaseConfig getActiveConfig() {
        return connectionManager.getActiveConfig();
    }

    @Override
    public DatabaseConnectionStatus testConnection(DatabaseConfig candidateConfig, String rawPassword) {
        return connectionManager.testConnection(candidateConfig, rawPassword);
    }

    @Override
    public void applyAndSaveConfiguration(DatabaseConfig newConfig, String rawPassword) {
        connectionManager.applyAndSaveConfiguration(newConfig, rawPassword);
    }

    @Override
    public void initializeAndSeedSchema(IStudyRepository repository) {
        schemaInitializer.initializeAndSeed(repository);
    }

    @Override
    public String getActiveStatusBadge() {
        return connectionManager.getActiveStatusBadge();
    }

    @Override
    public boolean isPoolHealthy() {
        return connectionManager.isPoolHealthy();
    }

    @Override
    public int getRequiredTableCount() {
        return OracleDBConnectionManager.REQUIRED_TABLES.size();
    }
}
