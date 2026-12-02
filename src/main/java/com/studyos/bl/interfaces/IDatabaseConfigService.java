package com.studyos.bl.interfaces;

import com.studyos.bl.model.DatabaseConfig;
import com.studyos.bl.model.DatabaseConnectionStatus;

public interface IDatabaseConfigService {

    DatabaseConfig getActiveConfig();

    DatabaseConnectionStatus testConnection(DatabaseConfig candidateConfig, String rawPassword);

    void applyAndSaveConfiguration(DatabaseConfig newConfig, String rawPassword);

    void initializeAndSeedSchema(IStudyRepository repository);

    String getActiveStatusBadge();

    boolean isPoolHealthy();

    int getRequiredTableCount();
}
