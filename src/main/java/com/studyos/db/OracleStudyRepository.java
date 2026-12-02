package com.studyos.db;

import com.studyos.bl.interfaces.IStudyRepository;
import com.studyos.bl.model.AcademicCalendar;
import com.studyos.bl.model.AcademicPerson;
import com.studyos.bl.model.AppAction;
import com.studyos.bl.model.CalendarViewMode;
import com.studyos.bl.model.ClassroomAssignment;
import com.studyos.bl.model.ExamSchedule;
import com.studyos.bl.model.Instructor;
import com.studyos.bl.model.SessionSummaryDTO;
import com.studyos.bl.model.StudySession;
import com.studyos.bl.model.StudyTask;
import com.studyos.bl.model.Subject;
import com.studyos.bl.model.SubjectResource;
import com.studyos.bl.model.SyllabusTopic;
import com.studyos.bl.model.TaskPriority;
import com.studyos.bl.model.TaskStatus;
import com.studyos.bl.model.TeachingAssistant;
import com.studyos.bl.model.TopicStatus;
import com.studyos.bl.model.WorkspaceAction;
import com.studyos.bl.model.WorkspaceProfile;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class OracleStudyRepository implements IStudyRepository {
    private static final DateTimeFormatter ALERT_FMT = DateTimeFormatter.ofPattern("MMM dd HH:mm");
    private final OracleDBConnectionManager connectionManager;

    public OracleStudyRepository() {
        this(OracleDBConnectionManager.getInstance());
    }

    public OracleStudyRepository(OracleDBConnectionManager connectionManager) {
        this.connectionManager = connectionManager;
    }

    @Override
    public List<Subject> findAllSubjects() {
        String sql = "SELECT SUBJECT_ID, COURSE_CODE, TITLE, CREDIT_HOURS, COLOR_BADGE, INSTRUCTOR_ID "
                + "FROM SUBJECTS ORDER BY COURSE_CODE ASC";
        List<Subject> subjects = new ArrayList<>();
        Map<Integer, Subject> byId = new LinkedHashMap<>();

        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Subject subject = mapSubjectRow(rs);
                subjects.add(subject);
                byId.put(subject.getSubjectId(), subject);
            }
            if (!byId.isEmpty()) {
                loadTopicsForSubjects(conn, byId);
                loadExamsForSubjects(conn, byId);
                loadResourcesForSubjects(conn, byId);
            }
            return subjects;
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to fetch subjects: " + ex.getMessage(), ex);
        }
    }

    private void loadTopicsForSubjects(Connection conn, Map<Integer, Subject> byId) throws SQLException {
        String sql = "SELECT TOPIC_ID, SUBJECT_ID, WEEK_NUMBER, TOPIC_TITLE, DESCRIPTION, STATUS "
                + "FROM SEMESTER_OUTLINES ORDER BY WEEK_NUMBER ASC, TOPIC_ID ASC";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                SyllabusTopic topic = mapTopicRow(rs);
                Subject parent = byId.get(topic.getSubjectId());
                if (parent != null) {
                    parent.getSyllabusTopics().add(topic);
                }
            }
        }
    }

    private void loadExamsForSubjects(Connection conn, Map<Integer, Subject> byId) throws SQLException {
        String sql = "SELECT EXAM_ID, SUBJECT_ID, EXAM_TYPE, EXAM_DATETIME, SYLLABUS_SCOPE, COMPLETED "
                + "FROM EXAM_SCHEDULE ORDER BY EXAM_DATETIME ASC";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ExamSchedule exam = mapExamRow(rs);
                Subject parent = byId.get(exam.getSubjectId());
                if (parent != null) {
                    parent.getExams().add(exam);
                }
            }
        }
    }

    private void loadResourcesForSubjects(Connection conn, Map<Integer, Subject> byId) throws SQLException {
        String sql = "SELECT RESOURCE_ID, SUBJECT_ID, LABEL, CATEGORY_TAG, CANONICAL_PATH, FILE_EXTENSION "
                + "FROM SUBJECT_RESOURCES ORDER BY CATEGORY_TAG ASC, LABEL ASC";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                SubjectResource resource = mapResourceRow(rs);
                Subject parent = byId.get(resource.getSubjectId());
                if (parent != null) {
                    parent.getResources().add(resource);
                }
            }
        }
    }

    @Override
    public boolean isCourseCodeUnique(String code) {
        if (code == null || code.isBlank()) {
            return false;
        }
        String sql = "SELECT COUNT(*) FROM SUBJECTS WHERE UPPER(COURSE_CODE) = UPPER(?)";
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, code.trim());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) == 0;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to check course code uniqueness: " + ex.getMessage(), ex);
        }
    }

    @Override
    public Subject saveSubject(Subject s) {
        String sql = "INSERT INTO SUBJECTS (COURSE_CODE, TITLE, CREDIT_HOURS, COLOR_BADGE, INSTRUCTOR_ID) "
                + "VALUES (?, ?, ?, ?, ?)";
        Connection conn = null;
        try {
            conn = connectionManager.getConnection();
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql, new String[]{"SUBJECT_ID"})) {
                ps.setString(1, s.getCourseCode().trim().toUpperCase());
                ps.setString(2, s.getTitle().trim());
                ps.setInt(3, s.getCreditHours());
                ps.setString(4, s.getColorBadge());
                setNullableInt(ps, 5, s.getInstructorId());
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        s.setSubjectId(keys.getInt(1));
                    }
                }
            }
            conn.commit();
            return s;
        } catch (SQLException ex) {
            rollbackQuietly(conn);
            throw new IllegalStateException("Failed to save subject: " + ex.getMessage(), ex);
        } finally {
            closeWithAutoCommitRestore(conn);
        }
    }

    @Override
    public void updateSubject(Subject s) {
        String sql = "UPDATE SUBJECTS SET COURSE_CODE = ?, TITLE = ?, CREDIT_HOURS = ?, COLOR_BADGE = ?, "
                + "INSTRUCTOR_ID = ? WHERE SUBJECT_ID = ?";
        Connection conn = null;
        try {
            conn = connectionManager.getConnection();
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, s.getCourseCode().trim().toUpperCase());
                ps.setString(2, s.getTitle().trim());
                ps.setInt(3, s.getCreditHours());
                ps.setString(4, s.getColorBadge());
                setNullableInt(ps, 5, s.getInstructorId());
                ps.setInt(6, s.getSubjectId());
                ps.executeUpdate();
            }
            conn.commit();
        } catch (SQLException ex) {
            rollbackQuietly(conn);
            throw new IllegalStateException("Failed to update subject: " + ex.getMessage(), ex);
        } finally {
            closeWithAutoCommitRestore(conn);
        }
    }

    @Override
    public void deleteSubject(int subjectId) {
        String sql = "DELETE FROM SUBJECTS WHERE SUBJECT_ID = ?";
        Connection conn = null;
        try {
            conn = connectionManager.getConnection();
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, subjectId);
                ps.executeUpdate();
            }
            conn.commit();
        } catch (SQLException ex) {
            rollbackQuietly(conn);
            throw new IllegalStateException("Failed to delete subject: " + ex.getMessage(), ex);
        } finally {
            closeWithAutoCommitRestore(conn);
        }
    }

    @Override
    public List<StudyTask> findAllTasks() {
        String sql = "SELECT TASK_ID, SUBJECT_ID, DESCRIPTION, PRIORITY, DUE_DATE, STATUS "
                + "FROM STUDY_TASKS ORDER BY DUE_DATE ASC, TASK_ID DESC";
        List<StudyTask> tasks = new ArrayList<>();
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                StudyTask task = mapTaskRow(rs);
                if (task.getStatus() == TaskStatus.PENDING && task.isOverdue()) {
                    task.setStatus(TaskStatus.OVERDUE);
                }
                tasks.add(task);
            }
            return tasks;
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to fetch study tasks: " + ex.getMessage(), ex);
        }
    }

    @Override
    public StudyTask saveTask(StudyTask t) {
        String sql = "INSERT INTO STUDY_TASKS (SUBJECT_ID, DESCRIPTION, PRIORITY, DUE_DATE, STATUS) "
                + "VALUES (?, ?, ?, ?, ?)";
        Connection conn = null;
        try {
            conn = connectionManager.getConnection();
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql, new String[]{"TASK_ID"})) {
                setNullableInt(ps, 1, t.getSubjectId());
                ps.setString(2, t.getDescription().trim());
                ps.setString(3, (t.getPriority() != null ? t.getPriority() : TaskPriority.MEDIUM).name());
                if (t.getDueDate() != null) {
                    ps.setTimestamp(4, Timestamp.valueOf(LocalDateTime.of(t.getDueDate(), LocalTime.of(23, 59))));
                } else {
                    ps.setNull(4, Types.TIMESTAMP);
                }
                TaskStatus effective = t.getStatus() != null ? t.getStatus() : TaskStatus.PENDING;
                if (effective == TaskStatus.PENDING && t.isOverdue()) {
                    effective = TaskStatus.OVERDUE;
                    t.setStatus(effective);
                }
                ps.setString(5, effective.name());
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        t.setTaskId(keys.getInt(1));
                    }
                }
            }
            conn.commit();
            return t;
        } catch (SQLException ex) {
            rollbackQuietly(conn);
            throw new IllegalStateException("Failed to save study task: " + ex.getMessage(), ex);
        } finally {
            closeWithAutoCommitRestore(conn);
        }
    }

    @Override
    public void updateTask(StudyTask t) {
        String sql = "UPDATE STUDY_TASKS SET SUBJECT_ID = ?, DESCRIPTION = ?, PRIORITY = ?, DUE_DATE = ?, STATUS = ? "
                + "WHERE TASK_ID = ?";
        Connection conn = null;
        try {
            conn = connectionManager.getConnection();
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setNullableInt(ps, 1, t.getSubjectId());
                ps.setString(2, t.getDescription().trim());
                ps.setString(3, (t.getPriority() != null ? t.getPriority() : TaskPriority.MEDIUM).name());
                if (t.getDueDate() != null) {
                    ps.setTimestamp(4, Timestamp.valueOf(LocalDateTime.of(t.getDueDate(), LocalTime.of(23, 59))));
                } else {
                    ps.setNull(4, Types.TIMESTAMP);
                }
                TaskStatus effective = t.getStatus() != null ? t.getStatus() : TaskStatus.PENDING;
                if (effective != TaskStatus.COMPLETED) {
                    effective = (t.getDueDate() != null && t.getDueDate().isBefore(LocalDate.now()))
                            ? TaskStatus.OVERDUE
                            : TaskStatus.PENDING;
                    t.setStatus(effective);
                }
                ps.setString(5, effective.name());
                ps.setInt(6, t.getTaskId());
                ps.executeUpdate();
            }
            conn.commit();
        } catch (SQLException ex) {
            rollbackQuietly(conn);
            throw new IllegalStateException("Failed to update study task: " + ex.getMessage(), ex);
        } finally {
            closeWithAutoCommitRestore(conn);
        }
    }

    @Override
    public void updateTaskStatus(int taskId, TaskStatus status) {
        String sql = "UPDATE STUDY_TASKS SET STATUS = ? WHERE TASK_ID = ?";
        Connection conn = null;
        try {
            conn = connectionManager.getConnection();
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, status.name());
                ps.setInt(2, taskId);
                ps.executeUpdate();
            }
            conn.commit();
        } catch (SQLException ex) {
            rollbackQuietly(conn);
            throw new IllegalStateException("Failed to update task status: " + ex.getMessage(), ex);
        } finally {
            closeWithAutoCommitRestore(conn);
        }
    }

    @Override
    public void deleteTask(int taskId) {
        String sql = "DELETE FROM STUDY_TASKS WHERE TASK_ID = ?";
        Connection conn = null;
        try {
            conn = connectionManager.getConnection();
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, taskId);
                ps.executeUpdate();
            }
            conn.commit();
        } catch (SQLException ex) {
            rollbackQuietly(conn);
            throw new IllegalStateException("Failed to delete study task: " + ex.getMessage(), ex);
        } finally {
            closeWithAutoCommitRestore(conn);
        }
    }

    @Override
    public Subject findSubjectWithTopics(int subjectId) {
        String subjectSql = "SELECT SUBJECT_ID, COURSE_CODE, TITLE, CREDIT_HOURS, COLOR_BADGE, INSTRUCTOR_ID "
                + "FROM SUBJECTS WHERE SUBJECT_ID = ?";
        String topicSql = "SELECT TOPIC_ID, SUBJECT_ID, WEEK_NUMBER, TOPIC_TITLE, DESCRIPTION, STATUS "
                + "FROM SEMESTER_OUTLINES WHERE SUBJECT_ID = ? ORDER BY WEEK_NUMBER ASC, TOPIC_ID ASC";
        try (Connection conn = connectionManager.getConnection()) {
            Subject subject;
            try (PreparedStatement ps = conn.prepareStatement(subjectSql)) {
                ps.setInt(1, subjectId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return null;
                    }
                    subject = mapSubjectRow(rs);
                }
            }
            try (PreparedStatement ps = conn.prepareStatement(topicSql)) {
                ps.setInt(1, subjectId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        subject.getSyllabusTopics().add(mapTopicRow(rs));
                    }
                }
            }
            return subject;
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to load subject outline: " + ex.getMessage(), ex);
        }
    }

    @Override
    public SyllabusTopic saveTopic(SyllabusTopic topic) {
        String sql = "INSERT INTO SEMESTER_OUTLINES (SUBJECT_ID, WEEK_NUMBER, TOPIC_TITLE, DESCRIPTION, STATUS) "
                + "VALUES (?, ?, ?, ?, ?)";
        Connection conn = null;
        try {
            conn = connectionManager.getConnection();
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql, new String[]{"TOPIC_ID"})) {
                ps.setInt(1, topic.getSubjectId());
                ps.setInt(2, topic.getWeekNumber());
                ps.setString(3, topic.getTopicTitle().trim());
                ps.setString(4, topic.getDescription() != null ? topic.getDescription().trim() : "");
                ps.setString(5, (topic.getStatus() != null ? topic.getStatus() : TopicStatus.UNCOVERED).name());
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        topic.setTopicId(keys.getInt(1));
                    }
                }
            }
            conn.commit();
            return topic;
        } catch (SQLException ex) {
            rollbackQuietly(conn);
            throw new IllegalStateException("Failed to save syllabus topic: " + ex.getMessage(), ex);
        } finally {
            closeWithAutoCommitRestore(conn);
        }
    }

    @Override
    public int batchSaveTopics(List<SyllabusTopic> topics) {
        if (topics == null || topics.isEmpty()) {
            return 0;
        }
        String sql = "INSERT INTO SEMESTER_OUTLINES (SUBJECT_ID, WEEK_NUMBER, TOPIC_TITLE, DESCRIPTION, STATUS) "
                + "VALUES (?, ?, ?, ?, ?)";
        Connection conn = null;
        try {
            conn = connectionManager.getConnection();
            conn.setAutoCommit(false);
            int inserted = 0;
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                for (SyllabusTopic topic : topics) {
                    ps.setInt(1, topic.getSubjectId());
                    ps.setInt(2, topic.getWeekNumber());
                    ps.setString(3, topic.getTopicTitle().trim());
                    ps.setString(4, topic.getDescription() != null ? topic.getDescription().trim() : "");
                    ps.setString(5, (topic.getStatus() != null ? topic.getStatus() : TopicStatus.UNCOVERED).name());
                    ps.addBatch();
                    inserted++;
                }
                ps.executeBatch();
            }
            conn.commit();
            return inserted;
        } catch (SQLException ex) {
            rollbackQuietly(conn);
            throw new IllegalStateException("Batch syllabus import failed: " + ex.getMessage(), ex);
        } finally {
            closeWithAutoCommitRestore(conn);
        }
    }

    @Override
    public void updateTopicStatus(int topicId, TopicStatus status) {
        String sql = "UPDATE SEMESTER_OUTLINES SET STATUS = ? WHERE TOPIC_ID = ?";
        Connection conn = null;
        try {
            conn = connectionManager.getConnection();
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, status.name());
                ps.setInt(2, topicId);
                ps.executeUpdate();
            }
            conn.commit();
        } catch (SQLException ex) {
            rollbackQuietly(conn);
            throw new IllegalStateException("Failed to update topic status: " + ex.getMessage(), ex);
        } finally {
            closeWithAutoCommitRestore(conn);
        }
    }

    @Override
    public Set<String> findExistingAssignmentIds() {
        String sql = "SELECT ASSIGNMENT_ID FROM CLASSROOM_ASSIGNMENTS";
        Set<String> ids = new HashSet<>();
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ids.add(rs.getString(1));
            }
            return ids;
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to read existing Classroom assignment IDs: " + ex.getMessage(), ex);
        }
    }

    @Override
    public int upsertClassroomAssignments(List<ClassroomAssignment> list) {
        if (list == null || list.isEmpty()) {
            return 0;
        }
        String updateSql = "UPDATE CLASSROOM_ASSIGNMENTS SET SUBJECT_ID = ?, COURSE_NAME = ?, TITLE = ?, "
                + "DESCRIPTION = ?, DUE_DATE = ?, SUBMISSION_URL = ? WHERE ASSIGNMENT_ID = ?";
        String insertSql = "INSERT INTO CLASSROOM_ASSIGNMENTS "
                + "(ASSIGNMENT_ID, SUBJECT_ID, COURSE_NAME, TITLE, DESCRIPTION, DUE_DATE, SUBMISSION_URL) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        Connection conn = null;
        try {
            conn = connectionManager.getConnection();
            conn.setAutoCommit(false);
            int affected = 0;
            try (PreparedStatement updatePs = conn.prepareStatement(updateSql);
                 PreparedStatement insertPs = conn.prepareStatement(insertSql)) {
                for (ClassroomAssignment item : list) {
                    setNullableInt(updatePs, 1, item.getSubjectId());
                    updatePs.setString(2, item.getCourseName());
                    updatePs.setString(3, item.getTitle());
                    updatePs.setString(4, item.getDescription());
                    setNullableTimestamp(updatePs, 5, item.getDueDate());
                    updatePs.setString(6, item.getSubmissionUrl());
                    updatePs.setString(7, item.getAssignmentId());

                    int updated = updatePs.executeUpdate();
                    if (updated == 0) {
                        insertPs.setString(1, item.getAssignmentId());
                        setNullableInt(insertPs, 2, item.getSubjectId());
                        insertPs.setString(3, item.getCourseName());
                        insertPs.setString(4, item.getTitle());
                        insertPs.setString(5, item.getDescription());
                        setNullableTimestamp(insertPs, 6, item.getDueDate());
                        insertPs.setString(7, item.getSubmissionUrl());
                        insertPs.executeUpdate();
                    }
                    affected++;
                }
            }
            conn.commit();
            return affected;
        } catch (SQLException ex) {
            rollbackQuietly(conn);
            throw new IllegalStateException("Failed to upsert Classroom assignments: " + ex.getMessage(), ex);
        } finally {
            closeWithAutoCommitRestore(conn);
        }
    }

    @Override
    public List<ClassroomAssignment> findAllClassroomAssignments() {
        String sql = "SELECT ASSIGNMENT_ID, SUBJECT_ID, COURSE_NAME, TITLE, DESCRIPTION, DUE_DATE, SUBMISSION_URL "
                + "FROM CLASSROOM_ASSIGNMENTS ORDER BY DUE_DATE ASC";
        List<ClassroomAssignment> items = new ArrayList<>();
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                items.add(mapClassroomRow(rs));
            }
            return items;
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to fetch Classroom assignments: " + ex.getMessage(), ex);
        }
    }

    @Override
    public ClassroomAssignment findClassroomAssignmentById(String id) {
        String sql = "SELECT ASSIGNMENT_ID, SUBJECT_ID, COURSE_NAME, TITLE, DESCRIPTION, DUE_DATE, SUBMISSION_URL "
                + "FROM CLASSROOM_ASSIGNMENTS WHERE ASSIGNMENT_ID = ?";
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapClassroomRow(rs) : null;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to find Classroom assignment: " + ex.getMessage(), ex);
        }
    }

    @Override
    public List<WorkspaceProfile> findAllWorkspaces() {
        String wsSql = "SELECT WORKSPACE_ID, SUBJECT_ID, WORKSPACE_NAME, CREATED_AT "
                + "FROM WORKSPACE_PROFILES ORDER BY WORKSPACE_NAME ASC";
        String actSql = "SELECT ACTION_ID, WORKSPACE_ID, ACTION_TYPE, TARGET_PATH_OR_URL, LAUNCH_ARGUMENTS, SEQUENCE_ORDER "
                + "FROM WORKSPACE_ACTIONS ORDER BY SEQUENCE_ORDER ASC, ACTION_ID ASC";
        List<WorkspaceProfile> list = new ArrayList<>();
        Map<Integer, WorkspaceProfile> byId = new LinkedHashMap<>();

        try (Connection conn = connectionManager.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(wsSql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    WorkspaceProfile ws = mapWorkspaceRow(rs);
                    list.add(ws);
                    byId.put(ws.getWorkspaceId(), ws);
                }
            }
            if (!byId.isEmpty()) {
                try (PreparedStatement ps = conn.prepareStatement(actSql);
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        int wsId = rs.getInt("WORKSPACE_ID");
                        WorkspaceProfile parent = byId.get(wsId);
                        if (parent != null) {
                            hydrateWorkspaceAction(parent, rs);
                        }
                    }
                }
            }
            return list;
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to fetch workspaces: " + ex.getMessage(), ex);
        }
    }

    @Override
    public WorkspaceProfile saveWorkspace(WorkspaceProfile ws) {
        Connection conn = null;
        try {
            conn = connectionManager.getConnection();
            conn.setAutoCommit(false);

            if (ws.getWorkspaceId() <= 0) {
                String insertWs = "INSERT INTO WORKSPACE_PROFILES (SUBJECT_ID, WORKSPACE_NAME, CREATED_AT) "
                        + "VALUES (?, ?, ?)";
                try (PreparedStatement ps = conn.prepareStatement(insertWs, new String[]{"WORKSPACE_ID"})) {
                    setNullableInt(ps, 1, ws.getSubjectId());
                    ps.setString(2, ws.getWorkspaceName().trim());
                    LocalDateTime created = ws.getCreatedAt() != null ? ws.getCreatedAt() : LocalDateTime.now();
                    ps.setTimestamp(3, Timestamp.valueOf(created));
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (keys.next()) {
                            ws.setWorkspaceId(keys.getInt(1));
                        }
                    }
                }
            } else {
                String updateWs = "UPDATE WORKSPACE_PROFILES SET SUBJECT_ID = ?, WORKSPACE_NAME = ? WHERE WORKSPACE_ID = ?";
                try (PreparedStatement ps = conn.prepareStatement(updateWs)) {
                    setNullableInt(ps, 1, ws.getSubjectId());
                    ps.setString(2, ws.getWorkspaceName().trim());
                    ps.setInt(3, ws.getWorkspaceId());
                    ps.executeUpdate();
                }
                try (PreparedStatement delActions = conn.prepareStatement(
                        "DELETE FROM WORKSPACE_ACTIONS WHERE WORKSPACE_ID = ?")) {
                    delActions.setInt(1, ws.getWorkspaceId());
                    delActions.executeUpdate();
                }
            }

            String insertAct = "INSERT INTO WORKSPACE_ACTIONS "
                    + "(WORKSPACE_ID, ACTION_TYPE, TARGET_PATH_OR_URL, LAUNCH_ARGUMENTS, SEQUENCE_ORDER) "
                    + "VALUES (?, ?, ?, ?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(insertAct, new String[]{"ACTION_ID"})) {
                int seq = 1;
                for (WorkspaceAction action : ws.getActions()) {
                    action.setSequenceOrder(seq++);
                    ps.setInt(1, ws.getWorkspaceId());
                    ps.setString(2, action.getActionType());
                    ps.setString(3, action.getTargetPathOrUrl());
                    if (action instanceof AppAction app && app.getLaunchArguments() != null) {
                        ps.setString(4, app.getLaunchArguments());
                    } else {
                        ps.setNull(4, Types.VARCHAR);
                    }
                    ps.setInt(5, action.getSequenceOrder());
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (keys.next()) {
                            action.setActionId(keys.getInt(1));
                        }
                    }
                }
            }

            conn.commit();
            return ws;
        } catch (SQLException ex) {
            rollbackQuietly(conn);
            throw new IllegalStateException("Failed to save workspace profile: " + ex.getMessage(), ex);
        } finally {
            closeWithAutoCommitRestore(conn);
        }
    }

    @Override
    public WorkspaceProfile findWorkspaceById(int wsId) {
        String wsSql = "SELECT WORKSPACE_ID, SUBJECT_ID, WORKSPACE_NAME, CREATED_AT "
                + "FROM WORKSPACE_PROFILES WHERE WORKSPACE_ID = ?";
        String actSql = "SELECT ACTION_ID, WORKSPACE_ID, ACTION_TYPE, TARGET_PATH_OR_URL, LAUNCH_ARGUMENTS, SEQUENCE_ORDER "
                + "FROM WORKSPACE_ACTIONS WHERE WORKSPACE_ID = ? ORDER BY SEQUENCE_ORDER ASC, ACTION_ID ASC";
        try (Connection conn = connectionManager.getConnection()) {
            WorkspaceProfile ws;
            try (PreparedStatement ps = conn.prepareStatement(wsSql)) {
                ps.setInt(1, wsId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return null;
                    }
                    ws = mapWorkspaceRow(rs);
                }
            }
            try (PreparedStatement ps = conn.prepareStatement(actSql)) {
                ps.setInt(1, wsId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        hydrateWorkspaceAction(ws, rs);
                    }
                }
            }
            return ws;
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to load workspace by ID: " + ex.getMessage(), ex);
        }
    }

    @Override
    public void deleteWorkspace(int wsId) {
        String sql = "DELETE FROM WORKSPACE_PROFILES WHERE WORKSPACE_ID = ?";
        Connection conn = null;
        try {
            conn = connectionManager.getConnection();
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, wsId);
                ps.executeUpdate();
            }
            conn.commit();
        } catch (SQLException ex) {
            rollbackQuietly(conn);
            throw new IllegalStateException("Failed to delete workspace: " + ex.getMessage(), ex);
        } finally {
            closeWithAutoCommitRestore(conn);
        }
    }

    @Override
    public List<ExamSchedule> findAllExams() {
        String sql = "SELECT EXAM_ID, SUBJECT_ID, EXAM_TYPE, EXAM_DATETIME, SYLLABUS_SCOPE, COMPLETED "
                + "FROM EXAM_SCHEDULE ORDER BY COMPLETED ASC, EXAM_DATETIME ASC";
        List<ExamSchedule> exams = new ArrayList<>();
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                exams.add(mapExamRow(rs));
            }
            return exams;
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to fetch exam schedules: " + ex.getMessage(), ex);
        }
    }

    @Override
    public ExamSchedule saveExam(ExamSchedule exam) {
        String sql = "INSERT INTO EXAM_SCHEDULE (SUBJECT_ID, EXAM_TYPE, EXAM_DATETIME, SYLLABUS_SCOPE, COMPLETED) "
                + "VALUES (?, ?, ?, ?, ?)";
        Connection conn = null;
        try {
            conn = connectionManager.getConnection();
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql, new String[]{"EXAM_ID"})) {
                ps.setInt(1, exam.getSubjectId());
                ps.setString(2, exam.getExamType().trim());
                ps.setTimestamp(3, Timestamp.valueOf(exam.getExamDateTime()));
                ps.setString(4, exam.getSyllabusScope() != null ? exam.getSyllabusScope().trim() : "");
                ps.setInt(5, exam.isCompleted() ? 1 : 0);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        exam.setExamId(keys.getInt(1));
                    }
                }
            }
            conn.commit();
            return exam;
        } catch (SQLException ex) {
            rollbackQuietly(conn);
            throw new IllegalStateException("Failed to schedule exam: " + ex.getMessage(), ex);
        } finally {
            closeWithAutoCommitRestore(conn);
        }
    }

    @Override
    public void updateExam(ExamSchedule exam) {
        String sql = "UPDATE EXAM_SCHEDULE SET SUBJECT_ID = ?, EXAM_TYPE = ?, EXAM_DATETIME = ?, "
                + "SYLLABUS_SCOPE = ?, COMPLETED = ? WHERE EXAM_ID = ?";
        Connection conn = null;
        try {
            conn = connectionManager.getConnection();
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, exam.getSubjectId());
                ps.setString(2, exam.getExamType().trim());
                ps.setTimestamp(3, Timestamp.valueOf(exam.getExamDateTime()));
                ps.setString(4, exam.getSyllabusScope() != null ? exam.getSyllabusScope().trim() : "");
                ps.setInt(5, exam.isCompleted() ? 1 : 0);
                ps.setInt(6, exam.getExamId());
                ps.executeUpdate();
            }
            conn.commit();
        } catch (SQLException ex) {
            rollbackQuietly(conn);
            throw new IllegalStateException("Failed to update exam schedule: " + ex.getMessage(), ex);
        } finally {
            closeWithAutoCommitRestore(conn);
        }
    }

    @Override
    public void markExamCompleted(int examId) {
        String sql = "UPDATE EXAM_SCHEDULE SET COMPLETED = 1 WHERE EXAM_ID = ?";
        Connection conn = null;
        try {
            conn = connectionManager.getConnection();
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, examId);
                ps.executeUpdate();
            }
            conn.commit();
        } catch (SQLException ex) {
            rollbackQuietly(conn);
            throw new IllegalStateException("Failed to mark exam completed: " + ex.getMessage(), ex);
        } finally {
            closeWithAutoCommitRestore(conn);
        }
    }

    @Override
    public void deleteExam(int examId) {
        String sql = "DELETE FROM EXAM_SCHEDULE WHERE EXAM_ID = ?";
        Connection conn = null;
        try {
            conn = connectionManager.getConnection();
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, examId);
                ps.executeUpdate();
            }
            conn.commit();
        } catch (SQLException ex) {
            rollbackQuietly(conn);
            throw new IllegalStateException("Failed to delete exam schedule: " + ex.getMessage(), ex);
        } finally {
            closeWithAutoCommitRestore(conn);
        }
    }

    @Override
    public List<SubjectResource> findResourcesBySubject(int subjectId) {
        String sql = "SELECT RESOURCE_ID, SUBJECT_ID, LABEL, CATEGORY_TAG, CANONICAL_PATH, FILE_EXTENSION "
                + "FROM SUBJECT_RESOURCES WHERE SUBJECT_ID = ? ORDER BY CATEGORY_TAG ASC, LABEL ASC";
        List<SubjectResource> resources = new ArrayList<>();
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, subjectId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resources.add(mapResourceRow(rs));
                }
            }
            return resources;
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to fetch subject resources: " + ex.getMessage(), ex);
        }
    }

    @Override
    public SubjectResource saveResource(SubjectResource res) {
        String sql = "INSERT INTO SUBJECT_RESOURCES (SUBJECT_ID, LABEL, CATEGORY_TAG, CANONICAL_PATH, FILE_EXTENSION) "
                + "VALUES (?, ?, ?, ?, ?)";
        Connection conn = null;
        try {
            conn = connectionManager.getConnection();
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql, new String[]{"RESOURCE_ID"})) {
                ps.setInt(1, res.getSubjectId());
                ps.setString(2, res.getLabel().trim());
                ps.setString(3, res.getCategoryTag());
                ps.setString(4, res.getCanonicalPath().trim());
                ps.setString(5, res.getFileExtension() != null ? res.getFileExtension() : "");
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        res.setResourceId(keys.getInt(1));
                    }
                }
            }
            conn.commit();
            return res;
        } catch (SQLException ex) {
            rollbackQuietly(conn);
            throw new IllegalStateException("Failed to save subject resource pointer: " + ex.getMessage(), ex);
        } finally {
            closeWithAutoCommitRestore(conn);
        }
    }

    @Override
    public void updateResourcePath(int id, String newPath) {
        String ext = extractExtension(newPath);
        String sql = "UPDATE SUBJECT_RESOURCES SET CANONICAL_PATH = ?, FILE_EXTENSION = ? WHERE RESOURCE_ID = ?";
        Connection conn = null;
        try {
            conn = connectionManager.getConnection();
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, newPath.trim());
                ps.setString(2, ext);
                ps.setInt(3, id);
                ps.executeUpdate();
            }
            conn.commit();
        } catch (SQLException ex) {
            rollbackQuietly(conn);
            throw new IllegalStateException("Failed to relocate resource path: " + ex.getMessage(), ex);
        } finally {
            closeWithAutoCommitRestore(conn);
        }
    }

    @Override
    public void deleteResource(int id) {
        String sql = "DELETE FROM SUBJECT_RESOURCES WHERE RESOURCE_ID = ?";
        Connection conn = null;
        try {
            conn = connectionManager.getConnection();
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, id);
                ps.executeUpdate();
            }
            conn.commit();
        } catch (SQLException ex) {
            rollbackQuietly(conn);
            throw new IllegalStateException("Failed to delete resource pointer: " + ex.getMessage(), ex);
        } finally {
            closeWithAutoCommitRestore(conn);
        }
    }

    @Override
    public AcademicCalendar findCalendarItems(YearMonth month) {
        YearMonth target = month != null ? month : YearMonth.now();
        AcademicCalendar calendar = new AcademicCalendar(1, target, CalendarViewMode.MONTHLY);
        List<StudyTask> tasks = findAllTasks();
        List<ClassroomAssignment> assignments = findAllClassroomAssignments();
        List<ExamSchedule> exams = findAllExams();
        calendar.plotEntries(tasks, assignments, exams);
        return calendar;
    }

    @Override
    public StudySession saveSession(StudySession session) {
        String sql = "INSERT INTO STUDY_SESSIONS "
                + "(WORKSPACE_ID, SESSION_START, SESSION_END, DURATION_MINUTES, COMPLETED_TASKS, PRODUCTIVITY_SCORE, NOTES) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        Connection conn = null;
        try {
            conn = connectionManager.getConnection();
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql, new String[]{"SESSION_ID"})) {
                setNullableInt(ps, 1, session.getWorkspaceId());
                LocalDateTime start = session.getSessionStart() != null ? session.getSessionStart() : LocalDateTime.now();
                LocalDateTime end = session.getSessionEnd() != null ? session.getSessionEnd() : LocalDateTime.now();
                ps.setTimestamp(2, Timestamp.valueOf(start));
                ps.setTimestamp(3, Timestamp.valueOf(end));
                ps.setLong(4, session.getDurationMinutes());
                ps.setInt(5, session.getCompletedTasks());
                ps.setDouble(6, session.getProductivityScore());
                ps.setString(7, session.getNotes() != null ? session.getNotes().trim() : "");
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        session.setSessionId(keys.getInt(1));
                    }
                }
            }
            conn.commit();
            return session;
        } catch (SQLException ex) {
            rollbackQuietly(conn);
            throw new IllegalStateException("Failed to save study session: " + ex.getMessage(), ex);
        } finally {
            closeWithAutoCommitRestore(conn);
        }
    }

    @Override
    public SessionSummaryDTO getSessionActivityMetrics(int sessionId) {
        SessionSummaryDTO dto = new SessionSummaryDTO();
        try (Connection conn = connectionManager.getConnection()) {
            String sessionAggSql = "SELECT COUNT(*), COALESCE(SUM(DURATION_MINUTES), 0), "
                    + "COALESCE(AVG(PRODUCTIVITY_SCORE), 0) FROM STUDY_SESSIONS";
            try (PreparedStatement ps = conn.prepareStatement(sessionAggSql);
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    dto.setTotalSessionsCount(rs.getInt(1));
                    dto.setTotalFocusMinutes(rs.getLong(2));
                    dto.setAverageProductivityScore(Math.round(rs.getDouble(3) * 10.0) / 10.0);
                }
            }

            if (sessionId > 0) {
                String singleSql = "SELECT SESSION_ID, WORKSPACE_ID, SESSION_START, SESSION_END, "
                        + "DURATION_MINUTES, COMPLETED_TASKS, PRODUCTIVITY_SCORE, NOTES "
                        + "FROM STUDY_SESSIONS WHERE SESSION_ID = ?";
                try (PreparedStatement ps = conn.prepareStatement(singleSql)) {
                    ps.setInt(1, sessionId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            dto.setFocusedSession(mapSessionRow(rs));
                        }
                    }
                }
            }

            int completed = 0;
            int pending = 0;
            int overdue = 0;
            LocalDate today = LocalDate.now();
            String taskSql = "SELECT STATUS, DUE_DATE FROM STUDY_TASKS";
            try (PreparedStatement ps = conn.prepareStatement(taskSql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String statusStr = rs.getString("STATUS");
                    Timestamp dueTs = rs.getTimestamp("DUE_DATE");
                    LocalDate due = dueTs != null ? dueTs.toLocalDateTime().toLocalDate() : null;
                    if ("COMPLETED".equalsIgnoreCase(statusStr)) {
                        completed++;
                    } else if ("OVERDUE".equalsIgnoreCase(statusStr) || (due != null && due.isBefore(today))) {
                        overdue++;
                    } else {
                        pending++;
                    }
                }
            }
            dto.setCompletedTasksCount(completed);
            dto.setPendingTasksCount(pending);
            dto.setOverdueTasksCount(overdue);

            String chartSql = "SELECT COALESCE(s.COURSE_CODE, 'General') AS CODE, "
                    + "SUM(CASE WHEN t.STATUS = 'COMPLETED' THEN 1 ELSE 0 END) AS DONE_CNT, "
                    + "COUNT(t.TASK_ID) AS TOTAL_CNT "
                    + "FROM STUDY_TASKS t LEFT JOIN SUBJECTS s ON t.SUBJECT_ID = s.SUBJECT_ID "
                    + "GROUP BY COALESCE(s.COURSE_CODE, 'General') ORDER BY CODE ASC";
            Map<String, Integer> doneMap = new LinkedHashMap<>();
            Map<String, Integer> totalMap = new LinkedHashMap<>();
            try (PreparedStatement ps = conn.prepareStatement(chartSql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String code = rs.getString("CODE");
                    doneMap.put(code, rs.getInt("DONE_CNT"));
                    totalMap.put(code, rs.getInt("TOTAL_CNT"));
                }
            }
            dto.setCompletedTasksBySubject(doneMap);
            dto.setTotalTasksBySubject(totalMap);

            List<String> alerts = new ArrayList<>();
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime cutoff = now.plusHours(48);

            String urgentTaskSql = "SELECT DESCRIPTION, DUE_DATE FROM STUDY_TASKS "
                    + "WHERE STATUS <> 'COMPLETED' AND DUE_DATE IS NOT NULL AND DUE_DATE <= ? ORDER BY DUE_DATE ASC";
            try (PreparedStatement ps = conn.prepareStatement(urgentTaskSql)) {
                ps.setTimestamp(1, Timestamp.valueOf(cutoff));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        LocalDateTime dt = rs.getTimestamp("DUE_DATE").toLocalDateTime();
                        String prefix = dt.toLocalDate().isBefore(today) ? "[OVERDUE TASK] " : "[Task Due] ";
                        alerts.add(prefix + rs.getString("DESCRIPTION") + " (" + dt.toLocalDate() + ")");
                    }
                }
            }

            String urgentGcrSql = "SELECT COURSE_NAME, TITLE, DUE_DATE FROM CLASSROOM_ASSIGNMENTS "
                    + "WHERE DUE_DATE IS NOT NULL AND DUE_DATE >= ? AND DUE_DATE <= ? ORDER BY DUE_DATE ASC";
            try (PreparedStatement ps = conn.prepareStatement(urgentGcrSql)) {
                ps.setTimestamp(1, Timestamp.valueOf(now.minusHours(2)));
                ps.setTimestamp(2, Timestamp.valueOf(cutoff));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        LocalDateTime dt = rs.getTimestamp("DUE_DATE").toLocalDateTime();
                        alerts.add("[Classroom] " + rs.getString("COURSE_NAME") + ": "
                                + rs.getString("TITLE") + " (Due " + dt.format(ALERT_FMT) + ")");
                    }
                }
            }

            String urgentExamSql = "SELECT s.COURSE_CODE, e.EXAM_TYPE, e.EXAM_DATETIME "
                    + "FROM EXAM_SCHEDULE e JOIN SUBJECTS s ON e.SUBJECT_ID = s.SUBJECT_ID "
                    + "WHERE e.COMPLETED = 0 AND e.EXAM_DATETIME >= ? AND e.EXAM_DATETIME <= ? "
                    + "ORDER BY e.EXAM_DATETIME ASC";
            try (PreparedStatement ps = conn.prepareStatement(urgentExamSql)) {
                ps.setTimestamp(1, Timestamp.valueOf(now.minusHours(1)));
                ps.setTimestamp(2, Timestamp.valueOf(cutoff));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        LocalDateTime dt = rs.getTimestamp("EXAM_DATETIME").toLocalDateTime();
                        alerts.add("[EXAM] " + rs.getString("COURSE_CODE") + " " + rs.getString("EXAM_TYPE")
                                + " at " + dt.format(ALERT_FMT));
                    }
                }
            }
            dto.setUrgentDeadlines48h(alerts);
            return dto;
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to aggregate session metrics: " + ex.getMessage(), ex);
        }
    }

    @Override
    public List<AcademicPerson> findAllAcademicContacts() {
        String sql = "SELECT PERSON_ID, ROLE_TYPE, NAME, DESIGNATION, DEPARTMENT, "
                + "OFFICE_NUMBER, OFFICE_HOURS, EMAIL, ASSIGNED_LAB "
                + "FROM ACADEMIC_CONTACTS ORDER BY ROLE_TYPE ASC, NAME ASC";
        List<AcademicPerson> contacts = new ArrayList<>();
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                contacts.add(mapContactRow(rs));
            }
            return contacts;
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to fetch academic contacts: " + ex.getMessage(), ex);
        }
    }

    @Override
    public AcademicPerson saveAcademicContact(AcademicPerson contact) {
        String insertSql = "INSERT INTO ACADEMIC_CONTACTS "
                + "(ROLE_TYPE, NAME, DESIGNATION, DEPARTMENT, OFFICE_NUMBER, OFFICE_HOURS, EMAIL, ASSIGNED_LAB) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        String updateSql = "UPDATE ACADEMIC_CONTACTS SET ROLE_TYPE = ?, NAME = ?, DESIGNATION = ?, "
                + "DEPARTMENT = ?, OFFICE_NUMBER = ?, OFFICE_HOURS = ?, EMAIL = ?, ASSIGNED_LAB = ? "
                + "WHERE PERSON_ID = ?";
        Connection conn = null;
        try {
            conn = connectionManager.getConnection();
            conn.setAutoCommit(false);

            if (contact.getPersonId() <= 0) {
                try (PreparedStatement ps = conn.prepareStatement(insertSql, new String[]{"PERSON_ID"})) {
                    bindContactParams(ps, contact);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (keys.next()) {
                            contact.setPersonId(keys.getInt(1));
                        }
                    }
                }
            } else {
                try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
                    bindContactParams(ps, contact);
                    ps.setInt(9, contact.getPersonId());
                    ps.executeUpdate();
                }
            }

            conn.commit();
            return contact;
        } catch (SQLException ex) {
            rollbackQuietly(conn);
            throw new IllegalStateException("Failed to save academic contact: " + ex.getMessage(), ex);
        } finally {
            closeWithAutoCommitRestore(conn);
        }
    }

    @Override
    public void deleteAcademicContact(int personId) {
        String sql = "DELETE FROM ACADEMIC_CONTACTS WHERE PERSON_ID = ?";
        Connection conn = null;
        try {
            conn = connectionManager.getConnection();
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, personId);
                ps.executeUpdate();
            }
            conn.commit();
        } catch (SQLException ex) {
            rollbackQuietly(conn);
            throw new IllegalStateException("Failed to delete academic contact: " + ex.getMessage(), ex);
        } finally {
            closeWithAutoCommitRestore(conn);
        }
    }

    private void bindContactParams(PreparedStatement ps, AcademicPerson contact) throws SQLException {
        String roleType;
        String designation = null;
        String assignedLab = null;

        switch (contact) {
            case Instructor inst -> {
                roleType = "INSTRUCTOR";
                designation = inst.getDesignation() != null ? inst.getDesignation().trim() : "Lecturer";
            }
            case TeachingAssistant ta -> {
                roleType = "TA";
                assignedLab = ta.getAssignedLab() != null ? ta.getAssignedLab().trim() : "Computing Lab";
            }
            default -> throw new IllegalArgumentException("Unsupported academic contact role: " + contact.getClass().getSimpleName());
        }

        ps.setString(1, roleType);
        ps.setString(2, contact.getName().trim());
        if (designation != null) {
            ps.setString(3, designation);
        } else {
            ps.setNull(3, Types.VARCHAR);
        }
        ps.setString(4, contact.getDepartment() != null && !contact.getDepartment().isBlank()
                ? contact.getDepartment().trim()
                : "Computer Science");
        ps.setString(5, contact.getOfficeNumber().trim());
        ps.setString(6, contact.getOfficeHours().trim());
        ps.setString(7, contact.getEmail().trim());
        if (assignedLab != null) {
            ps.setString(8, assignedLab);
        } else {
            ps.setNull(8, Types.VARCHAR);
        }
    }

    private Subject mapSubjectRow(ResultSet rs) throws SQLException {
        int instRaw = rs.getInt("INSTRUCTOR_ID");
        Integer instructorId = rs.wasNull() ? null : instRaw;
        return new Subject(
                rs.getInt("SUBJECT_ID"),
                rs.getString("COURSE_CODE"),
                rs.getString("TITLE"),
                rs.getInt("CREDIT_HOURS"),
                rs.getString("COLOR_BADGE"),
                instructorId
        );
    }

    private StudyTask mapTaskRow(ResultSet rs) throws SQLException {
        int subRaw = rs.getInt("SUBJECT_ID");
        Integer subjectId = rs.wasNull() ? null : subRaw;
        Timestamp dueTs = rs.getTimestamp("DUE_DATE");
        LocalDate dueDate = dueTs != null ? dueTs.toLocalDateTime().toLocalDate() : null;
        TaskPriority priority = TaskPriority.valueOf(rs.getString("PRIORITY").toUpperCase());
        TaskStatus status = TaskStatus.valueOf(rs.getString("STATUS").toUpperCase());
        return new StudyTask(
                rs.getInt("TASK_ID"),
                subjectId,
                rs.getString("DESCRIPTION"),
                priority,
                dueDate,
                status
        );
    }

    private SyllabusTopic mapTopicRow(ResultSet rs) throws SQLException {
        return new SyllabusTopic(
                rs.getInt("TOPIC_ID"),
                rs.getInt("SUBJECT_ID"),
                rs.getInt("WEEK_NUMBER"),
                rs.getString("TOPIC_TITLE"),
                rs.getString("DESCRIPTION"),
                TopicStatus.valueOf(rs.getString("STATUS").toUpperCase())
        );
    }

    private ClassroomAssignment mapClassroomRow(ResultSet rs) throws SQLException {
        int subRaw = rs.getInt("SUBJECT_ID");
        Integer subjectId = rs.wasNull() ? null : subRaw;
        Timestamp dueTs = rs.getTimestamp("DUE_DATE");
        LocalDateTime due = dueTs != null ? dueTs.toLocalDateTime() : null;
        return new ClassroomAssignment(
                rs.getString("ASSIGNMENT_ID"),
                subjectId,
                rs.getString("COURSE_NAME"),
                rs.getString("TITLE"),
                rs.getString("DESCRIPTION"),
                due,
                rs.getString("SUBMISSION_URL")
        );
    }

    private WorkspaceProfile mapWorkspaceRow(ResultSet rs) throws SQLException {
        int subRaw = rs.getInt("SUBJECT_ID");
        Integer subjectId = rs.wasNull() ? null : subRaw;
        Timestamp createdTs = rs.getTimestamp("CREATED_AT");
        LocalDateTime created = createdTs != null ? createdTs.toLocalDateTime() : LocalDateTime.now();
        return new WorkspaceProfile(
                rs.getInt("WORKSPACE_ID"),
                subjectId,
                rs.getString("WORKSPACE_NAME"),
                created
        );
    }

    private void hydrateWorkspaceAction(WorkspaceProfile ws, ResultSet rs) throws SQLException {
        String type = rs.getString("ACTION_TYPE");
        String target = rs.getString("TARGET_PATH_OR_URL");
        String args = rs.getString("LAUNCH_ARGUMENTS");
        WorkspaceAction created = ws.createAction(type, target, args);
        created.setActionId(rs.getInt("ACTION_ID"));
        created.setSequenceOrder(rs.getInt("SEQUENCE_ORDER"));
    }

    private ExamSchedule mapExamRow(ResultSet rs) throws SQLException {
        Timestamp dt = rs.getTimestamp("EXAM_DATETIME");
        return new ExamSchedule(
                rs.getInt("EXAM_ID"),
                rs.getInt("SUBJECT_ID"),
                rs.getString("EXAM_TYPE"),
                dt != null ? dt.toLocalDateTime() : null,
                rs.getString("SYLLABUS_SCOPE"),
                rs.getInt("COMPLETED") == 1
        );
    }

    private SubjectResource mapResourceRow(ResultSet rs) throws SQLException {
        return new SubjectResource(
                rs.getInt("RESOURCE_ID"),
                rs.getInt("SUBJECT_ID"),
                rs.getString("LABEL"),
                rs.getString("CATEGORY_TAG"),
                rs.getString("CANONICAL_PATH"),
                rs.getString("FILE_EXTENSION")
        );
    }

    private StudySession mapSessionRow(ResultSet rs) throws SQLException {
        int wsRaw = rs.getInt("WORKSPACE_ID");
        Integer wsId = rs.wasNull() ? null : wsRaw;
        Timestamp startTs = rs.getTimestamp("SESSION_START");
        Timestamp endTs = rs.getTimestamp("SESSION_END");
        return new StudySession(
                rs.getInt("SESSION_ID"),
                wsId,
                startTs != null ? startTs.toLocalDateTime() : null,
                endTs != null ? endTs.toLocalDateTime() : null,
                rs.getLong("DURATION_MINUTES"),
                rs.getInt("COMPLETED_TASKS"),
                rs.getDouble("PRODUCTIVITY_SCORE"),
                rs.getString("NOTES")
        );
    }

    private AcademicPerson mapContactRow(ResultSet rs) throws SQLException {
        int personId = rs.getInt("PERSON_ID");
        String roleType = rs.getString("ROLE_TYPE");
        String name = rs.getString("NAME");
        String department = rs.getString("DEPARTMENT");
        String officeNumber = rs.getString("OFFICE_NUMBER");
        String officeHours = rs.getString("OFFICE_HOURS");
        String email = rs.getString("EMAIL");

        if ("TA".equalsIgnoreCase(roleType)) {
            return new TeachingAssistant(
                    personId,
                    name,
                    email,
                    department,
                    officeNumber,
                    officeHours,
                    rs.getString("ASSIGNED_LAB")
            );
        }
        return new Instructor(
                personId,
                name,
                email,
                department,
                officeNumber,
                officeHours,
                rs.getString("DESIGNATION")
        );
    }

    private void setNullableInt(PreparedStatement ps, int index, Integer value) throws SQLException {
        if (value == null || value <= 0) {
            ps.setNull(index, Types.INTEGER);
        } else {
            ps.setInt(index, value);
        }
    }

    private void setNullableTimestamp(PreparedStatement ps, int index, LocalDateTime dt) throws SQLException {
        if (dt == null) {
            ps.setNull(index, Types.TIMESTAMP);
        } else {
            ps.setTimestamp(index, Timestamp.valueOf(dt));
        }
    }

    private String extractExtension(String path) {
        if (path == null) {
            return "";
        }
        String trimmed = path.trim();
        if (trimmed.toLowerCase().startsWith("http://") || trimmed.toLowerCase().startsWith("https://")) {
            return "URL";
        }
        int dot = trimmed.lastIndexOf('.');
        if (dot >= 0 && dot < trimmed.length() - 1 && trimmed.length() - dot <= 10) {
            return trimmed.substring(dot + 1).toUpperCase();
        }
        return "FILE";
    }

    private void rollbackQuietly(Connection conn) {
        if (conn != null) {
            try {
                conn.rollback();
            } catch (SQLException ignored) {
            }
        }
    }

    private void closeWithAutoCommitRestore(Connection conn) {
        if (conn != null) {
            try {
                conn.setAutoCommit(true);
            } catch (SQLException ignored) {
            }
            try {
                conn.close();
            } catch (SQLException ignored) {
            }
        }
    }
}
