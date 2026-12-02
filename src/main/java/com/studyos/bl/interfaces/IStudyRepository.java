package com.studyos.bl.interfaces;

import com.studyos.bl.model.AcademicCalendar;
import com.studyos.bl.model.AcademicPerson;
import com.studyos.bl.model.ClassroomAssignment;
import com.studyos.bl.model.ExamSchedule;
import com.studyos.bl.model.SessionSummaryDTO;
import com.studyos.bl.model.StudySession;
import com.studyos.bl.model.StudyTask;
import com.studyos.bl.model.Subject;
import com.studyos.bl.model.SubjectResource;
import com.studyos.bl.model.SyllabusTopic;
import com.studyos.bl.model.TaskStatus;
import com.studyos.bl.model.TopicStatus;
import com.studyos.bl.model.WorkspaceProfile;

import java.time.YearMonth;
import java.util.List;
import java.util.Set;

public interface IStudyRepository {

    List<Subject> findAllSubjects();

    boolean isCourseCodeUnique(String code);

    Subject saveSubject(Subject s);

    void updateSubject(Subject s);

    void deleteSubject(int subjectId);

    List<StudyTask> findAllTasks();

    StudyTask saveTask(StudyTask t);

    void updateTask(StudyTask t);

    void updateTaskStatus(int taskId, TaskStatus status);

    void deleteTask(int taskId);

    Subject findSubjectWithTopics(int subjectId);

    SyllabusTopic saveTopic(SyllabusTopic topic);

    int batchSaveTopics(List<SyllabusTopic> topics);

    void updateTopicStatus(int topicId, TopicStatus status);

    Set<String> findExistingAssignmentIds();

    int upsertClassroomAssignments(List<ClassroomAssignment> list);

    List<ClassroomAssignment> findAllClassroomAssignments();

    ClassroomAssignment findClassroomAssignmentById(String id);

    List<WorkspaceProfile> findAllWorkspaces();

    WorkspaceProfile saveWorkspace(WorkspaceProfile ws);

    WorkspaceProfile findWorkspaceById(int wsId);

    void deleteWorkspace(int wsId);

    List<ExamSchedule> findAllExams();

    ExamSchedule saveExam(ExamSchedule exam);

    void updateExam(ExamSchedule exam);

    void markExamCompleted(int examId);

    void deleteExam(int examId);

    List<SubjectResource> findResourcesBySubject(int subjectId);

    SubjectResource saveResource(SubjectResource res);

    void updateResourcePath(int id, String newPath);

    void deleteResource(int id);

    AcademicCalendar findCalendarItems(YearMonth month);

    StudySession saveSession(StudySession session);

    SessionSummaryDTO getSessionActivityMetrics(int sessionId);

    List<AcademicPerson> findAllAcademicContacts();

    AcademicPerson saveAcademicContact(AcademicPerson contact);

    void deleteAcademicContact(int personId);
}
