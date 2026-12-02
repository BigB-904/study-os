package com.studyos.bl.interfaces;

import com.studyos.bl.model.ClassroomAssignment;
import com.studyos.bl.model.ClassroomCourseDTO;
import com.studyos.bl.model.GoogleAuthToken;
import com.studyos.bl.model.SyncSimulationMode;

import java.io.IOException;
import java.util.List;

public interface IClassroomSyncAdapter {

    String buildAuthUrl(String loopbackUrl);

    GoogleAuthToken exchangeAuthCode(String code) throws IOException;

    List<ClassroomCourseDTO> fetchActiveCourses(GoogleAuthToken token) throws IOException;

    List<ClassroomAssignment> fetchCourseWork(GoogleAuthToken token, String courseId) throws IOException;

    default void setSimulationMode(SyncSimulationMode mode) {
    }

    default SyncSimulationMode getSimulationMode() {
        return SyncSimulationMode.NORMAL;
    }
}
