package com.studyos.bl.interfaces;

import java.io.IOException;

public interface IOSLauncherService {

    void launchExecutable(String path, String args) throws IOException;

    void openDirectory(String dirPath) throws IOException;

    void openFileInViewer(String filePath) throws IOException;

    void browseUrl(String url) throws IOException;
}
