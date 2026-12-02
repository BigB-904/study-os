package com.studyos.bl.model;

public class DatabaseConnectionStatus {
    private final boolean connected;
    private final boolean dualQueryPassed;
    private final int detectedTables;
    private final int expectedTables;
    private final String jdbcUrl;
    private final String summaryMessage;

    public DatabaseConnectionStatus(boolean connected,
                                    boolean dualQueryPassed,
                                    int detectedTables,
                                    int expectedTables,
                                    String jdbcUrl,
                                    String summaryMessage) {
        this.connected = connected;
        this.dualQueryPassed = dualQueryPassed;
        this.detectedTables = detectedTables;
        this.expectedTables = expectedTables;
        this.jdbcUrl = jdbcUrl;
        this.summaryMessage = summaryMessage;
    }

    public boolean isConnected() {
        return connected;
    }

    public boolean isDualQueryPassed() {
        return dualQueryPassed;
    }

    public int getDetectedTables() {
        return detectedTables;
    }

    public int getExpectedTables() {
        return expectedTables;
    }

    public String getJdbcUrl() {
        return jdbcUrl;
    }

    public String getSummaryMessage() {
        return summaryMessage;
    }
}
