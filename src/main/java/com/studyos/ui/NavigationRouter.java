package com.studyos.ui;

import com.studyos.bl.model.Subject;

import java.time.LocalDate;

public interface NavigationRouter {

    void goToSubjects();

    void goToTasks();

    void goToOutlines(Integer subjectId);

    void goToResources(Integer subjectId);

    void goToWorkspaces(Integer subjectId);

    void goToExams(Integer highlightExamId);

    void goToCalendar(LocalDate focusDate);

    void openSubjectEditor(Subject editingSubject);
}
