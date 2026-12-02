package com.studyos.db;

import com.studyos.bl.interfaces.ITokenEncryptionService;
import com.studyos.bl.model.DatabaseConfig;
import com.studyos.bl.model.DatabaseConnectionStatus;
import com.studyos.service.TokenEncryptionService;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

public final class OracleDBConnectionManager {
    public static final List<String> REQUIRED_TABLES = List.of(
            "ACADEMIC_CONTACTS",
            "SUBJECTS",
            "STUDY_TASKS",
            "SEMESTER_OUTLINES",
            "CLASSROOM_ASSIGNMENTS",
            "WORKSPACE_PROFILES",
            "WORKSPACE_ACTIONS",
            "EXAM_SCHEDULE",
            "SUBJECT_RESOURCES",
            "STUDY_SESSIONS"
    );

    private static volatile OracleDBConnectionManager instance;

    private final ITokenEncryptionService encryptionService;
    private HikariDataSource dataSource;
    private DatabaseConfig activeConfig;

    private OracleDBConnectionManager() {
        this.encryptionService = new TokenEncryptionService();
        ensureDataDirectory();
        DatabaseConfig saved = encryptionService.loadDatabaseConfig();
        try {
            initializePool(saved, encryptionService.decrypt(saved.getEncryptedPassword()));
        } catch (RuntimeException ex) {
            DatabaseConfig fallback = DatabaseConfig.defaultEmbedded();
            initializePool(fallback, "");
        }
    }

    public static OracleDBConnectionManager getInstance() {
        if (instance == null) {
            synchronized (OracleDBConnectionManager.class) {
                if (instance == null) {
                    instance = new OracleDBConnectionManager();
                }
            }
        }
        return instance;
    }

    private void ensureDataDirectory() {
        try {
            Files.createDirectories(Paths.get("./studyos_data"));
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot create ./studyos_data directory.", ex);
        }
    }

    private synchronized void initializePool(DatabaseConfig config, String plainPassword) {
        HikariConfig hikari = new HikariConfig();
        hikari.setJdbcUrl(config.buildJdbcUrl());
        if (config.isEmbeddedOracleMode()) {
            hikari.setDriverClassName("org.h2.Driver");
            hikari.setUsername("sa");
            hikari.setPassword("");
            hikari.setPoolName("StudyOS-H2-OraclePool");
        } else {
            hikari.setDriverClassName("oracle.jdbc.OracleDriver");
            hikari.setUsername(config.getUsername());
            hikari.setPassword(plainPassword != null ? plainPassword : "");
            hikari.setPoolName("StudyOS-External-OraclePool");
        }
        hikari.setMaximumPoolSize(8);
        hikari.setMinimumIdle(1);
        hikari.setConnectionTimeout(5000);
        hikari.setConnectionTestQuery("SELECT 1 FROM DUAL");

        HikariDataSource newDs = new HikariDataSource(hikari);
        HikariDataSource previous = this.dataSource;
        this.dataSource = newDs;
        this.activeConfig = config;
        if (previous != null && !previous.isClosed()) {
            previous.close();
        }
    }

    public synchronized Connection getConnection() throws SQLException {
        if (dataSource == null || dataSource.isClosed()) {
            initializePool(activeConfig != null ? activeConfig : DatabaseConfig.defaultEmbedded(),
                    activeConfig != null ? encryptionService.decrypt(activeConfig.getEncryptedPassword()) : "");
        }
        return dataSource.getConnection();
    }

    public void loadOracleDriver(boolean embeddedMode) throws ClassNotFoundException {
        if (embeddedMode) {
            ensureDataDirectory();
            Class.forName("org.h2.Driver");
        } else {
            Class.forName("oracle.jdbc.OracleDriver");
        }
    }

    public boolean testHandshake(Connection conn) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT 1 FROM DUAL");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() && rs.getInt(1) == 1;
        }
    }

    public int verifySchemaTables(Connection conn) throws SQLException {
        int count = 0;
        DatabaseMetaData meta = conn.getMetaData();
        String url = meta.getURL();
        String schemaPattern = (url != null && url.startsWith("jdbc:oracle:") && conn.getSchema() != null)
                ? conn.getSchema().toUpperCase()
                : null;
        for (String table : REQUIRED_TABLES) {
            try (ResultSet rs = meta.getTables(null, schemaPattern, table, new String[]{"TABLE"})) {
                if (rs.next()) {
                    count++;
                }
            }
        }
        return count;
    }

    public DatabaseConnectionStatus testConnection(DatabaseConfig candidateConfig, String rawPassword) {
        String url = candidateConfig.buildJdbcUrl();
        String user = candidateConfig.isEmbeddedOracleMode() ? "sa" : candidateConfig.getUsername();
        String pass;
        if (candidateConfig.isEmbeddedOracleMode()) {
            pass = "";
        } else if (rawPassword != null && !rawPassword.isEmpty()) {
            pass = rawPassword;
        } else {
            pass = encryptionService.decrypt(candidateConfig.getEncryptedPassword());
        }

        try {
            loadOracleDriver(candidateConfig.isEmbeddedOracleMode());
            DriverManager.setLoginTimeout(5);
            try (Connection conn = DriverManager.getConnection(url, user, pass)) {
                boolean dualOk = testHandshake(conn);
                int foundTables = verifySchemaTables(conn);
                String modeLabel = candidateConfig.isEmbeddedOracleMode()
                        ? "Embedded H2 (MODE=Oracle)"
                        : "External Oracle (" + candidateConfig.getHost() + ":" + candidateConfig.getPort() + ")";
                String msg = String.format("%s connected. SELECT 1 FROM DUAL succeeded. Verified %d/%d Study OS tables.",
                        modeLabel, foundTables, REQUIRED_TABLES.size());
                return new DatabaseConnectionStatus(true, dualOk, foundTables, REQUIRED_TABLES.size(), url, msg);
            }
        } catch (Exception ex) {
            int errorCode = (ex instanceof SQLException sqlEx) ? sqlEx.getErrorCode() : 0;
            String rawMsg = ex.getMessage() != null ? ex.getMessage() : "";
            String lowerMsg = rawMsg.toLowerCase();
            String friendlyError;
            if (errorCode == 12541 || rawMsg.contains("ORA-12541") || lowerMsg.contains("connection refused")
                    || lowerMsg.contains("network adapter could not establish")) {
                friendlyError = "ORA-12541: Cannot reach Oracle listener at specified host/port. Verify your Oracle service is running.";
            } else if (errorCode == 1017 || rawMsg.contains("ORA-01017") || lowerMsg.contains("invalid username/password")) {
                friendlyError = "ORA-01017: Authentication failed — Invalid Oracle username or password.";
            } else {
                friendlyError = "Connection failed: " + rawMsg;
            }
            return new DatabaseConnectionStatus(false, false, 0, REQUIRED_TABLES.size(), url, friendlyError);
        }
    }

    public synchronized void applyAndSaveConfiguration(DatabaseConfig newConfig, String rawPassword) {
        String effectivePassword = newConfig.isEmbeddedOracleMode()
                ? ""
                : ((rawPassword != null && !rawPassword.isEmpty())
                    ? rawPassword
                    : encryptionService.decrypt(newConfig.getEncryptedPassword()));
        initializePool(newConfig, effectivePassword);
        encryptionService.saveDatabaseConfig(newConfig, effectivePassword);
    }

    public synchronized DatabaseConfig getActiveConfig() {
        return activeConfig;
    }

    public String getActiveStatusBadge() {
        if (activeConfig == null) {
            return "DB: Disconnected";
        }
        if (activeConfig.isEmbeddedOracleMode()) {
            return "DB: H2 Oracle Mode";
        }
        return "DB: Oracle @" + activeConfig.getHost() + ":" + activeConfig.getPort();
    }

    public synchronized boolean isPoolHealthy() {
        try (Connection conn = getConnection()) {
            return testHandshake(conn);
        } catch (SQLException ex) {
            return false;
        }
    }

    public synchronized void shutdown() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
        }
    }
}
