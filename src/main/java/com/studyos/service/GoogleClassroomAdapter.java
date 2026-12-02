package com.studyos.service;

import com.studyos.bl.interfaces.IClassroomSyncAdapter;
import com.studyos.bl.model.ClassroomAssignment;
import com.studyos.bl.model.ClassroomCourseDTO;
import com.studyos.bl.model.GoogleAuthToken;
import com.studyos.bl.model.SyncSimulationMode;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

public class GoogleClassroomAdapter implements IClassroomSyncAdapter {
    private static final String DEFAULT_EMAIL = "student@nu.edu.pk";

    private volatile SyncSimulationMode simulationMode = SyncSimulationMode.NORMAL;
    private final AtomicInteger rateLimitAttempts = new AtomicInteger(0);

    @Override
    public String buildAuthUrl(String loopbackUrl) {
        String redirect = loopbackUrl != null ? loopbackUrl : "http://127.0.0.1:8888/Callback";
        return "https://accounts.google.com/o/oauth2/v2/auth?client_id=studyos-nu-desktop.apps.googleusercontent.com"
                + "&redirect_uri=" + URLEncoder.encode(redirect, StandardCharsets.UTF_8)
                + "&response_type=code"
                + "&scope=https://www.googleapis.com/auth/classroom.courses.readonly%20"
                + "https://www.googleapis.com/auth/classroom.coursework.me.readonly"
                + "&access_type=offline&prompt=consent";
    }

    @Override
    public GoogleAuthToken exchangeAuthCode(String code) throws IOException {
        if (code == null || code.isBlank()) {
            throw new IOException("Authorization code was empty or access was denied.");
        }
        String email = DEFAULT_EMAIL;
        if (code.contains(":")) {
            String candidate = code.substring(code.indexOf(':') + 1).trim();
            if (!candidate.isBlank() && candidate.contains("@")) {
                email = candidate;
            }
        }
        String tokenId = "GTOK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String accessToken = "ya29.sim_" + UUID.randomUUID().toString().replace("-", "");
        String rawRefreshToken = "1//0g_refresh_" + UUID.randomUUID().toString().replace("-", "");
        return new GoogleAuthToken(tokenId, email, accessToken, rawRefreshToken, LocalDateTime.now().plusDays(30));
    }

    @Override
    public List<ClassroomCourseDTO> fetchActiveCourses(GoogleAuthToken token) throws IOException {
        ensureValidToken(token);
        simulateNetworkConditions();

        List<ClassroomCourseDTO> courses = new ArrayList<>();
        courses.add(new ClassroomCourseDTO("GCR-COURSE-3004", "CS-3004", "Software Design & Analysis", "BCS-5H"));
        courses.add(new ClassroomCourseDTO("GCR-COURSE-2005", "CS-2005", "Database Systems", "BCS-5H"));
        courses.add(new ClassroomCourseDTO("GCR-COURSE-3009", "CS-3009", "Operating Systems", "BCS-5H"));
        courses.add(new ClassroomCourseDTO("GCR-COURSE-3005", "CS-3005", "Theory of Automata", "BCS-5H"));
        return courses;
    }

    @Override
    public List<ClassroomAssignment> fetchCourseWork(GoogleAuthToken token, String courseId) throws IOException {
        ensureValidToken(token);
        if (simulationMode == SyncSimulationMode.OFFLINE_ERROR) {
            throw new IOException("Network Unreachable: Unable to reach classroom.googleapis.com.");
        }

        LocalDateTime now = LocalDateTime.now().withSecond(0).withNano(0);
        List<ClassroomAssignment> items = new ArrayList<>();

        switch (courseId) {
            case "GCR-COURSE-3004" -> {
                items.add(new ClassroomAssignment(
                        "GCR-SDA-A3",
                        null,
                        "CS-3004 Software Design & Analysis",
                        "Deliverable 3: GRASP & GoF Sequence Diagrams + Code Mapping",
                        "Submit strict 3-layer Java 21 + JavaFX + Oracle JDBC implementation with 100% design-to-code trace.",
                        now.plusHours(36),
                        "https://classroom.google.com/u/0/h"
                ));
                items.add(new ClassroomAssignment(
                        "GCR-SDA-QUIZ4",
                        null,
                        "CS-3004 Software Design & Analysis",
                        "Case Study Reflection: Protected Variations & Adapter Pattern",
                        "Analyze how IStudyRepository and IClassroomSyncAdapter isolate external volatility.",
                        now.plusDays(6).withHour(23).withMinute(59),
                        "https://classroom.google.com/u/0/h"
                ));
            }
            case "GCR-COURSE-2005" -> {
                items.add(new ClassroomAssignment(
                        "GCR-DB-LAB12",
                        null,
                        "CS-2005 Database Systems",
                        "Lab 12: Oracle Indexing, Transactions & PreparedStatement Security",
                        "Demonstrate ACID rollback handling and SQL injection prevention in JDBC.",
                        now.plusDays(2).withHour(17).withMinute(0),
                        "https://classroom.google.com/u/0/h"
                ));
                items.add(new ClassroomAssignment(
                        "GCR-DB-PROJ",
                        null,
                        "CS-2005 Database Systems",
                        "Normalized Schema & Analytical Aggregations Report",
                        "Submit DDL script with foreign key cascades and GROUP BY / COUNT / SUM queries.",
                        now.plusDays(9).withHour(23).withMinute(59),
                        "https://classroom.google.com/u/0/h"
                ));
            }
            case "GCR-COURSE-3009" -> items.add(new ClassroomAssignment(
                    "GCR-OS-HW3",
                    null,
                    "CS-3009 Operating Systems",
                    "Assignment 3: Multithreaded Process Launcher & Synchronization",
                    "Implement concurrent child process spawning with bounded thread pools and graceful error recovery.",
                    now.plusDays(4).withHour(23).withMinute(59),
                    "https://classroom.google.com/u/0/h"
            ));
            case "GCR-COURSE-3005" -> items.add(new ClassroomAssignment(
                    "GCR-TOA-PS4",
                    null,
                    "CS-3005 Theory of Automata",
                    "Problem Set 4: Context-Free Grammars & Pushdown Automata",
                    "Construct deterministic and non-deterministic PDAs for nested expression grammars.",
                    now.plusDays(11).withHour(23).withMinute(59),
                    "https://classroom.google.com/u/0/h"
            ));
            default -> {
            }
        }
        return items;
    }

    private void ensureValidToken(GoogleAuthToken token) throws IOException {
        if (token == null || !token.isValid()) {
            throw new IOException("Google OAuth token is missing or expired. Please connect your Google account.");
        }
    }

    private void simulateNetworkConditions() throws IOException {
        try {
            Thread.sleep(250);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
        if (simulationMode == SyncSimulationMode.OFFLINE_ERROR) {
            throw new IOException("Network Offline (Simulated): Could not connect to classroom.googleapis.com:443.");
        }
        if (simulationMode == SyncSimulationMode.HTTP_429_RATE_LIMIT) {
            int attempt = rateLimitAttempts.incrementAndGet();
            if (attempt <= 2) {
                throw new IOException("HTTP 429 Too Many Requests: Google Classroom API rate limit exceeded (Attempt " + attempt + ").");
            }
            rateLimitAttempts.set(0);
        }
    }

    @Override
    public void setSimulationMode(SyncSimulationMode mode) {
        this.simulationMode = mode != null ? mode : SyncSimulationMode.NORMAL;
        this.rateLimitAttempts.set(0);
    }

    @Override
    public SyncSimulationMode getSimulationMode() {
        return simulationMode;
    }
}
