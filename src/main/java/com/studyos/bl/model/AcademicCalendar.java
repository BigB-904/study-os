package com.studyos.bl.model;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class AcademicCalendar {
    private int calendarId;
    private YearMonth activeMonth;
    private CalendarViewMode viewMode;
    private final List<CalendarEntry> entries = new ArrayList<>();

    public AcademicCalendar() {
        this.activeMonth = YearMonth.now();
        this.viewMode = CalendarViewMode.MONTHLY;
    }

    public AcademicCalendar(int calendarId, YearMonth activeMonth, CalendarViewMode viewMode) {
        this.calendarId = calendarId;
        this.activeMonth = activeMonth != null ? activeMonth : YearMonth.now();
        this.viewMode = viewMode != null ? viewMode : CalendarViewMode.MONTHLY;
    }

    public void plotEntries(List<StudyTask> tasks, List<ClassroomAssignment> gcr, List<ExamSchedule> exams) {
        entries.clear();
        if (tasks != null) {
            for (StudyTask task : tasks) {
                if (task.getDueDate() != null) {
                    entries.add(new CalendarEntry(
                            "TASK-" + task.getTaskId(),
                            CalendarEntryType.STUDY_TASK,
                            task.getSubjectId(),
                            task.getDescription(),
                            "Priority: " + task.getPriority() + " | Status: " + task.getStatus(),
                            LocalDateTime.of(task.getDueDate(), LocalTime.of(23, 59)),
                            task.getStatus() == TaskStatus.COMPLETED,
                            null,
                            null
                    ));
                }
            }
        }
        if (gcr != null) {
            for (ClassroomAssignment assignment : gcr) {
                if (assignment.getDueDate() != null) {
                    entries.add(new CalendarEntry(
                            assignment.getAssignmentId(),
                            CalendarEntryType.CLASSROOM_ASSIGNMENT,
                            assignment.getSubjectId(),
                            assignment.getTitle(),
                            assignment.getDescription(),
                            assignment.getDueDate(),
                            false,
                            assignment.getSubmissionUrl(),
                            assignment.getCourseName()
                    ));
                }
            }
        }
        if (exams != null) {
            for (ExamSchedule exam : exams) {
                if (exam.getExamDateTime() != null) {
                    entries.add(new CalendarEntry(
                            "EXAM-" + exam.getExamId(),
                            CalendarEntryType.EXAM,
                            exam.getSubjectId(),
                            exam.getExamType(),
                            exam.getSyllabusScope(),
                            exam.getExamDateTime(),
                            exam.isCompleted(),
                            null,
                            null
                    ));
                }
            }
        }
        entries.sort(Comparator.comparing(CalendarEntry::getDateTime));
    }

    public List<CalendarEntry> getChronologicalSchedule(LocalDate date, CalendarViewMode mode) {
        LocalDate anchor = date != null ? date : LocalDate.now();
        CalendarViewMode effectiveMode = mode != null ? mode : this.viewMode;
        if (effectiveMode == CalendarViewMode.WEEKLY_AGENDA) {
            LocalDate weekStart = anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            LocalDate weekEnd = weekStart.plusDays(6);
            return entries.stream()
                    .filter(e -> e.getDate() != null && !e.getDate().isBefore(weekStart) && !e.getDate().isAfter(weekEnd))
                    .sorted(Comparator.comparing(CalendarEntry::getDateTime))
                    .collect(Collectors.toList());
        }
        YearMonth targetMonth = YearMonth.from(anchor);
        return entries.stream()
                .filter(e -> e.getDate() != null && YearMonth.from(e.getDate()).equals(targetMonth))
                .sorted(Comparator.comparing(CalendarEntry::getDateTime))
                .collect(Collectors.toList());
    }

    public List<CalendarEntry> filterBySubject(Integer subjectId) {
        if (subjectId == null || subjectId <= 0) {
            return new ArrayList<>(entries);
        }
        return entries.stream()
                .filter(e -> subjectId.equals(e.getSubjectId()))
                .sorted(Comparator.comparing(CalendarEntry::getDateTime))
                .collect(Collectors.toList());
    }

    public List<CalendarEntry> filterBySubjects(Set<Integer> allowedSubjectIds, boolean includeUnassigned) {
        return entries.stream()
                .filter(e -> {
                    if (e.getSubjectId() == null || e.getSubjectId() <= 0) {
                        return includeUnassigned;
                    }
                    return allowedSubjectIds != null && allowedSubjectIds.contains(e.getSubjectId());
                })
                .sorted(Comparator.comparing(CalendarEntry::getDateTime))
                .collect(Collectors.toList());
    }

    public int getCalendarId() {
        return calendarId;
    }

    public void setCalendarId(int calendarId) {
        this.calendarId = calendarId;
    }

    public YearMonth getActiveMonth() {
        return activeMonth;
    }

    public void setActiveMonth(YearMonth activeMonth) {
        this.activeMonth = activeMonth;
    }

    public CalendarViewMode getViewMode() {
        return viewMode;
    }

    public void setViewMode(CalendarViewMode viewMode) {
        this.viewMode = viewMode;
    }

    public List<CalendarEntry> getEntries() {
        return new ArrayList<>(entries);
    }
}
