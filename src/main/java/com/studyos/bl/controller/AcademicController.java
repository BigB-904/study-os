package com.studyos.bl.controller;

import com.studyos.bl.interfaces.IOSLauncherService;
import com.studyos.bl.interfaces.IStudyRepository;
import com.studyos.bl.model.AcademicCalendar;
import com.studyos.bl.model.AcademicPerson;
import com.studyos.bl.model.ClassroomAssignment;
import com.studyos.bl.model.ExamSchedule;
import com.studyos.bl.model.StudyTask;
import com.studyos.bl.model.Subject;
import com.studyos.bl.model.SubjectResource;
import com.studyos.bl.model.SyllabusTopic;
import com.studyos.bl.model.TaskPriority;
import com.studyos.bl.model.TaskStatus;
import com.studyos.bl.model.TopicStatus;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

public class AcademicController {
    private final IStudyRepository repository;
    private final IOSLauncherService osLauncher;
    private final StudyEventBus eventBus;
    private final List<Subject> subjectCache = new ArrayList<>();
    private Runnable taskCompletedHook;

    public AcademicController(IStudyRepository repository, IOSLauncherService osLauncher, StudyEventBus eventBus) {
        this.repository = repository;
        this.osLauncher = osLauncher;
        this.eventBus = eventBus;
    }

    public void setTaskCompletedHook(Runnable taskCompletedHook) {
        this.taskCompletedHook = taskCompletedHook;
    }

    public void addSubjectChangeListener(SubjectChangeListener listener) {
        eventBus.register(listener);
    }

    public synchronized List<Subject> updateSubjectCache() {
        List<Subject> fresh = repository.findAllSubjects();
        subjectCache.clear();
        subjectCache.addAll(fresh);
        return new ArrayList<>(subjectCache);
    }

    public synchronized List<Subject> getSubjectCache() {
        return Collections.unmodifiableList(new ArrayList<>(subjectCache));
    }

    public List<Subject> getAllSubjects() {
        return updateSubjectCache();
    }

    public boolean isCourseCodeAvailable(String code, Integer editingSubjectId) {
        if (code == null || code.isBlank()) {
            return false;
        }
        String normalized = code.trim();
        if (editingSubjectId != null && editingSubjectId > 0) {
            List<Subject> existingList = subjectCache.isEmpty() ? updateSubjectCache() : getSubjectCache();
            for (Subject existing : existingList) {
                if (existing.getCourseCode().equalsIgnoreCase(normalized)) {
                    return existing.getSubjectId() == editingSubjectId;
                }
            }
            return true;
        }
        return repository.isCourseCodeUnique(normalized);
    }

    public Subject createSubject(String courseCode,
                                 String title,
                                 int creditHours,
                                 String colorBadge,
                                 Integer instructorId) {
        validateSubjectFields(courseCode, title, creditHours);
        if (!repository.isCourseCodeUnique(courseCode.trim())) {
            throw new IllegalArgumentException("Course code '" + courseCode.trim().toUpperCase() + "' already exists.");
        }
        String badge = (colorBadge != null && !colorBadge.isBlank()) ? colorBadge.trim() : "#7C4D33";
        Subject created = repository.saveSubject(
                new Subject(0, courseCode.trim().toUpperCase(), title.trim(), creditHours, badge, instructorId)
        );
        updateSubjectCache();
        eventBus.notifyAcademicDataChanged();
        return created;
    }

    public void updateSubject(Subject subject,
                              String courseCode,
                              String title,
                              int creditHours,
                              String colorBadge,
                              Integer instructorId) {
        if (subject == null || subject.getSubjectId() <= 0) {
            throw new IllegalArgumentException("Invalid subject selected for editing.");
        }
        validateSubjectFields(courseCode, title, creditHours);
        if (!isCourseCodeAvailable(courseCode, subject.getSubjectId())) {
            throw new IllegalArgumentException("Course code '" + courseCode.trim().toUpperCase() + "' is already used by another subject.");
        }
        subject.setCourseCode(courseCode.trim().toUpperCase());
        subject.setTitle(title.trim());
        subject.setCreditHours(creditHours);
        subject.setColorBadge((colorBadge != null && !colorBadge.isBlank()) ? colorBadge.trim() : "#7C4D33");
        subject.setInstructorId(instructorId);
        repository.updateSubject(subject);
        updateSubjectCache();
        eventBus.notifyAcademicDataChanged();
    }

    public void deleteSubject(int subjectId) {
        repository.deleteSubject(subjectId);
        updateSubjectCache();
        eventBus.notifyAcademicDataChanged();
    }

    private void validateSubjectFields(String courseCode, String title, int creditHours) {
        if (courseCode == null || courseCode.isBlank()) {
            throw new IllegalArgumentException("Course code is required (e.g., CS-3004).");
        }
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Subject title is required.");
        }
        if (creditHours < 1 || creditHours > 6) {
            throw new IllegalArgumentException("Credit hours must be between 1 and 6.");
        }
    }

    public List<AcademicPerson> getAllAcademicContacts() {
        return repository.findAllAcademicContacts();
    }

    public AcademicPerson saveAcademicContact(AcademicPerson contact) {
        if (contact == null) {
            throw new IllegalArgumentException("Contact details are required.");
        }
        if (contact.getName() == null || contact.getName().isBlank()) {
            throw new IllegalArgumentException("Name cannot be blank.");
        }
        if (contact.getEmail() == null || contact.getEmail().isBlank() || !contact.getEmail().contains("@")) {
            throw new IllegalArgumentException("Enter a valid academic email address containing '@'.");
        }
        if (contact.getOfficeNumber() == null || contact.getOfficeNumber().isBlank()) {
            throw new IllegalArgumentException("Office or room number cannot be blank (e.g., C-102).");
        }
        if (contact.getOfficeHours() == null || contact.getOfficeHours().isBlank()) {
            throw new IllegalArgumentException("Office or help-desk hours cannot be blank.");
        }
        AcademicPerson saved = repository.saveAcademicContact(contact);
        eventBus.notifyAcademicDataChanged();
        return saved;
    }

    public void deleteAcademicContact(int personId) {
        repository.deleteAcademicContact(personId);
        updateSubjectCache();
        eventBus.notifyAcademicDataChanged();
    }

    public List<StudyTask> getAllTasks() {
        return repository.findAllTasks();
    }

    public double recalculateDailyProgress() {
        List<StudyTask> tasks = repository.findAllTasks();
        if (tasks.isEmpty()) {
            return 0.0;
        }
        long completed = tasks.stream()
                .filter(t -> t.getStatus() == TaskStatus.COMPLETED)
                .count();
        return (completed * 100.0) / tasks.size();
    }

    public StudyTask createTask(Integer subjectId, String description, TaskPriority priority, LocalDate dueDate) {
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("Task description cannot be blank.");
        }
        LocalDate effectiveDue = dueDate != null ? dueDate : LocalDate.now();
        StudyTask task = new StudyTask(
                0,
                subjectId,
                description.trim(),
                priority != null ? priority : TaskPriority.MEDIUM,
                effectiveDue,
                effectiveDue.isBefore(LocalDate.now()) ? TaskStatus.OVERDUE : TaskStatus.PENDING
        );
        StudyTask saved = repository.saveTask(task);
        eventBus.notifyAcademicDataChanged();
        return saved;
    }

    public void updateTask(StudyTask task) {
        if (task == null || task.getTaskId() <= 0) {
            throw new IllegalArgumentException("Invalid task selected for update.");
        }
        if (task.getDescription() == null || task.getDescription().isBlank()) {
            throw new IllegalArgumentException("Task description cannot be blank.");
        }
        task.setDescription(task.getDescription().trim());
        if (task.getPriority() == null) {
            task.setPriority(TaskPriority.MEDIUM);
        }
        if (task.getStatus() != TaskStatus.COMPLETED) {
            task.markPending();
        }
        repository.updateTask(task);
        eventBus.notifyAcademicDataChanged();
    }

    public void toggleTaskStatus(StudyTask task, boolean completed) {
        if (task == null) {
            return;
        }
        boolean wasCompleted = task.getStatus() == TaskStatus.COMPLETED;
        if (completed) {
            task.markCompleted();
            if (!wasCompleted && taskCompletedHook != null) {
                taskCompletedHook.run();
            }
        } else {
            task.markPending();
        }
        repository.updateTaskStatus(task.getTaskId(), task.getStatus());
        eventBus.notifyAcademicDataChanged();
    }

    public void deleteTask(int taskId) {
        repository.deleteTask(taskId);
        eventBus.notifyAcademicDataChanged();
    }

    public Subject getSubjectWithTopics(int subjectId) {
        return repository.findSubjectWithTopics(subjectId);
    }

    public SyllabusTopic addTopicToSubject(Subject subject, int weekNumber, String title, String description) {
        if (subject == null || subject.getSubjectId() <= 0) {
            throw new IllegalArgumentException("Please select a valid subject first.");
        }
        SyllabusTopic topic = subject.addTopic(weekNumber, title, description);
        SyllabusTopic saved = repository.saveTopic(topic);
        updateSubjectCache();
        eventBus.notifyAcademicDataChanged();
        return saved;
    }

    public void updateTopicStatus(SyllabusTopic topic, TopicStatus newStatus) {
        if (topic == null) {
            return;
        }
        topic.toggleStatus(newStatus);
        repository.updateTopicStatus(topic.getTopicId(), topic.getStatus());
        updateSubjectCache();
        eventBus.notifyAcademicDataChanged();
    }

    public List<SyllabusTopic> parseOutlineFilePreview(int subjectId, Path filePath) throws IOException {
        if (subjectId <= 0) {
            throw new IllegalArgumentException("Select a target subject before importing an outline.");
        }
        List<String> lines = Files.readAllLines(filePath, StandardCharsets.UTF_8);
        List<SyllabusTopic> parsed = new ArrayList<>();
        int fallbackWeek = 1;

        for (String rawLine : lines) {
            String line = rawLine.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            String lower = line.toLowerCase();
            if (lower.startsWith("week,") || lower.startsWith("week_number,") || lower.startsWith("week|")) {
                continue;
            }

            String[] parts = line.contains("|")
                    ? line.split("\\|", 3)
                    : line.split(",", 3);

            int week = fallbackWeek;
            String title;
            String desc = "";

            if (parts.length >= 2) {
                String weekToken = parts[0].trim().replaceAll("(?i)^week\\s*", "");
                try {
                    week = Math.max(1, Integer.parseInt(weekToken));
                } catch (NumberFormatException ex) {
                    week = fallbackWeek;
                }
                title = parts[1].trim();
                if (parts.length >= 3) {
                    desc = parts[2].trim();
                }
            } else {
                title = line;
            }

            if (!title.isBlank()) {
                parsed.add(new SyllabusTopic(0, subjectId, week, stripQuotes(title), stripQuotes(desc), TopicStatus.UNCOVERED));
                fallbackWeek = week + 1;
            }
        }
        if (parsed.isEmpty()) {
            throw new IllegalArgumentException("No valid syllabus topics were found in the selected file.");
        }
        return parsed;
    }

    public int importBulkTopics(List<SyllabusTopic> previewTopics) {
        int count = repository.batchSaveTopics(previewTopics);
        updateSubjectCache();
        eventBus.notifyAcademicDataChanged();
        return count;
    }

    private String stripQuotes(String text) {
        if (text == null) {
            return "";
        }
        String t = text.trim();
        if (t.length() >= 2 && t.startsWith("\"") && t.endsWith("\"")) {
            return t.substring(1, t.length() - 1).trim();
        }
        return t;
    }

    public List<ExamSchedule> getAllExams() {
        return repository.findAllExams();
    }

    public ExamSchedule scheduleExam(Subject subject, String examType, LocalDateTime dateTime, String syllabusScope) {
        if (subject == null || subject.getSubjectId() <= 0) {
            throw new IllegalArgumentException("Please select a subject for the exam.");
        }
        if (dateTime == null) {
            throw new IllegalArgumentException("Exam date and time are required.");
        }
        ExamSchedule created = subject.scheduleExam(examType, dateTime, syllabusScope);
        ExamSchedule saved = repository.saveExam(created);
        updateSubjectCache();
        eventBus.notifyAcademicDataChanged();
        return saved;
    }

    public void updateExam(ExamSchedule exam) {
        if (exam == null || exam.getExamId() <= 0) {
            throw new IllegalArgumentException("Invalid exam selected.");
        }
        if (exam.getExamType() == null || exam.getExamType().isBlank()) {
            throw new IllegalArgumentException("Exam type cannot be blank.");
        }
        if (exam.getExamDateTime() == null) {
            throw new IllegalArgumentException("Exam date and time are required.");
        }
        if (!exam.isCompleted() && !exam.isFutureDate()) {
            throw new IllegalArgumentException("Exam date and time must be in the future.");
        }
        repository.updateExam(exam);
        updateSubjectCache();
        eventBus.notifyAcademicDataChanged();
    }

    public void markExamCompleted(int examId) {
        repository.markExamCompleted(examId);
        updateSubjectCache();
        eventBus.notifyAcademicDataChanged();
    }

    public void deleteExam(int examId) {
        repository.deleteExam(examId);
        updateSubjectCache();
        eventBus.notifyAcademicDataChanged();
    }

    public AcademicCalendar getAcademicCalendar(YearMonth month) {
        return repository.findCalendarItems(month);
    }

    public List<ClassroomAssignment> getAllClassroomAssignments() {
        return repository.findAllClassroomAssignments();
    }

    public ClassroomAssignment getClassroomAssignmentById(String id) {
        return repository.findClassroomAssignmentById(id);
    }

    public List<SubjectResource> getResourcesBySubject(int subjectId) {
        return repository.findResourcesBySubject(subjectId);
    }

    public SubjectResource addResourcePointer(int subjectId, String label, String categoryTag, String canonicalPath) {
        if (subjectId <= 0) {
            throw new IllegalArgumentException("Please select a subject.");
        }
        if (label == null || label.isBlank()) {
            throw new IllegalArgumentException("Resource label cannot be blank.");
        }
        if (categoryTag == null || categoryTag.isBlank()) {
            throw new IllegalArgumentException("Please select a resource category.");
        }
        if (canonicalPath == null || canonicalPath.isBlank()) {
            throw new IllegalArgumentException("File path or URL cannot be blank.");
        }
        String trimmedPath = canonicalPath.trim();
        String ext = resolveExtension(trimmedPath);
        SubjectResource resource = new SubjectResource(0, subjectId, label.trim(), categoryTag.trim(), trimmedPath, ext);
        SubjectResource saved = repository.saveResource(resource);
        updateSubjectCache();
        eventBus.notifyAcademicDataChanged();
        return saved;
    }

    public void relocateResourcePointer(int resourceId, String newPath) {
        if (newPath == null || newPath.isBlank()) {
            throw new IllegalArgumentException("New resource path cannot be blank.");
        }
        SubjectResource temp = new SubjectResource(resourceId, 0, "check", "check", newPath.trim(), "");
        if (!temp.verifyDiskReadability()) {
            throw new IllegalArgumentException("Selected target is not readable on disk or is an invalid URL.");
        }
        repository.updateResourcePath(resourceId, newPath.trim());
        updateSubjectCache();
        eventBus.notifyAcademicDataChanged();
    }

    public void deleteResourcePointer(int resourceId) {
        repository.deleteResource(resourceId);
        updateSubjectCache();
        eventBus.notifyAcademicDataChanged();
    }

    public void openResourceAsync(SubjectResource resource, Consumer<String> onError) {
        if (resource == null) {
            return;
        }
        if (!resource.verifyDiskReadability()) {
            if (onError != null) {
                onError.accept("Broken resource pointer: target cannot be read at '" + resource.getCanonicalPath()
                        + "'. Use 'Relocate' to repair it.");
            }
            return;
        }
        Thread opener = new Thread(() -> {
            try {
                osLauncher.openFileInViewer(resource.getCanonicalPath());
            } catch (IOException ex) {
                if (onError != null) {
                    onError.accept("Failed to open resource: " + ex.getMessage());
                }
            }
        }, "StudyOS-ResourceOpener");
        opener.setDaemon(true);
        opener.start();
    }

    private String resolveExtension(String path) {
        String lower = path.toLowerCase();
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            return "URL";
        }
        int dot = path.lastIndexOf('.');
        if (dot >= 0 && dot < path.length() - 1 && path.length() - dot <= 8) {
            return path.substring(dot + 1).toUpperCase();
        }
        return "FILE";
    }
}
