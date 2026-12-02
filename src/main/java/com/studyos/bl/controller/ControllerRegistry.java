package com.studyos.bl.controller;

public final class ControllerRegistry {
    private static AcademicController academicController;
    private static WorkspaceController workspaceController;
    private static ClassroomSyncController classroomSyncController;
    private static SystemConfigController systemConfigController;
    private static StudyEventBus eventBus;
    private static Runnable shutdownHook;

    private ControllerRegistry() {
    }

    public static void initialize(AcademicController academic,
                                  WorkspaceController workspace,
                                  ClassroomSyncController classroomSync,
                                  SystemConfigController systemConfig,
                                  StudyEventBus bus,
                                  Runnable onShutdown) {
        academicController = academic;
        workspaceController = workspace;
        classroomSyncController = classroomSync;
        systemConfigController = systemConfig;
        eventBus = bus;
        shutdownHook = onShutdown;
    }

    public static boolean isInitialized() {
        return academicController != null;
    }

    public static AcademicController getAcademicController() {
        return academicController;
    }

    public static WorkspaceController getWorkspaceController() {
        return workspaceController;
    }

    public static ClassroomSyncController getClassroomSyncController() {
        return classroomSyncController;
    }

    public static SystemConfigController getSystemConfigController() {
        return systemConfigController;
    }

    public static StudyEventBus getEventBus() {
        return eventBus;
    }

    public static void runShutdownHook() {
        if (shutdownHook != null) {
            shutdownHook.run();
        }
    }
}
