package com.studyos.bl.model;

public class DatabaseConfig {
    public static final String EMBEDDED_H2_ORACLE_URL =
            "jdbc:h2:file:./studyos_data/studyos;MODE=Oracle;DATABASE_TO_UPPER=TRUE";

    private String host;
    private int port;
    private String serviceNameOrSid;
    private String username;
    private String encryptedPassword;
    private boolean embeddedOracleMode;

    public DatabaseConfig() {
        this.host = "localhost";
        this.port = 1521;
        this.serviceNameOrSid = "XE";
        this.username = "sa";
        this.encryptedPassword = "";
        this.embeddedOracleMode = true;
    }

    public DatabaseConfig(String host,
                          int port,
                          String serviceNameOrSid,
                          String username,
                          String encryptedPassword,
                          boolean embeddedOracleMode) {
        this.host = host;
        this.port = port;
        this.serviceNameOrSid = serviceNameOrSid;
        this.username = username;
        this.encryptedPassword = encryptedPassword;
        this.embeddedOracleMode = embeddedOracleMode;
    }

    public static DatabaseConfig defaultEmbedded() {
        return new DatabaseConfig("localhost", 1521, "XE", "sa", "", true);
    }

    public String buildJdbcUrl() {
        if (embeddedOracleMode) {
            return EMBEDDED_H2_ORACLE_URL;
        }
        String cleanHost = (host != null && !host.isBlank()) ? host.trim() : "localhost";
        int cleanPort = port > 0 ? port : 1521;
        String cleanSid = (serviceNameOrSid != null && !serviceNameOrSid.isBlank())
                ? serviceNameOrSid.trim()
                : "XE";
        if (cleanSid.startsWith("/")) {
            return "jdbc:oracle:thin:@//" + cleanHost + ":" + cleanPort + cleanSid;
        }
        if (cleanSid.contains(".")) {
            return "jdbc:oracle:thin:@//" + cleanHost + ":" + cleanPort + "/" + cleanSid;
        }
        return "jdbc:oracle:thin:@" + cleanHost + ":" + cleanPort + ":" + cleanSid;
    }

    public String getHost() {
        return host;
    }

    public void setHost(String host) {
        this.host = host;
    }

    public int getPort() {
        return port;
    }

    public void setPort(int port) {
        this.port = port;
    }

    public String getServiceNameOrSid() {
        return serviceNameOrSid;
    }

    public void setServiceNameOrSid(String serviceNameOrSid) {
        this.serviceNameOrSid = serviceNameOrSid;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getEncryptedPassword() {
        return encryptedPassword;
    }

    public void setEncryptedPassword(String encryptedPassword) {
        this.encryptedPassword = encryptedPassword;
    }

    public boolean isEmbeddedOracleMode() {
        return embeddedOracleMode;
    }

    public void setEmbeddedOracleMode(boolean embeddedOracleMode) {
        this.embeddedOracleMode = embeddedOracleMode;
    }
}
