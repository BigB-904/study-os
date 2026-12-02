package com.studyos.service;

import com.studyos.bl.interfaces.IOSLauncherService;

import java.awt.Desktop;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class NativeOSLauncher implements IOSLauncherService {
    private static final Pattern ARG_TOKEN_PATTERN = Pattern.compile("\"([^\"]*)\"|(\\S+)");

    @Override
    public void launchExecutable(String path, String args) throws IOException {
        if (path == null || path.isBlank()) {
            throw new IOException("Executable path cannot be blank.");
        }
        Path execPath = Paths.get(path.trim());
        if (!Files.exists(execPath) || !Files.isRegularFile(execPath)) {
            throw new IOException("Executable file does not exist: " + path);
        }

        List<String> command = new ArrayList<>();
        command.add(execPath.toAbsolutePath().toString());
        if (args != null && !args.isBlank()) {
            Matcher matcher = ARG_TOKEN_PATTERN.matcher(args.trim());
            while (matcher.find()) {
                if (matcher.group(1) != null) {
                    command.add(matcher.group(1));
                } else if (matcher.group(2) != null) {
                    command.add(matcher.group(2));
                }
            }
        }

        ProcessBuilder pb = new ProcessBuilder(command);
        Path parent = execPath.toAbsolutePath().getParent();
        if (parent != null && Files.isDirectory(parent)) {
            pb.directory(parent.toFile());
        }
        pb.start();
    }

    @Override
    public void openDirectory(String dirPath) throws IOException {
        if (dirPath == null || dirPath.isBlank()) {
            throw new IOException("Directory path cannot be blank.");
        }
        Path folder = Paths.get(dirPath.trim());
        if (!Files.exists(folder) || !Files.isDirectory(folder)) {
            throw new IOException("Directory not found: " + dirPath);
        }
        File dirFile = folder.toAbsolutePath().toFile();
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
            Desktop.getDesktop().open(dirFile);
            return;
        }
        launchOsFallbackOpen(dirFile.getAbsolutePath());
    }

    @Override
    public void openFileInViewer(String filePath) throws IOException {
        if (filePath == null || filePath.isBlank()) {
            throw new IOException("Resource path cannot be blank.");
        }
        String trimmed = filePath.trim();
        if (trimmed.toLowerCase().startsWith("http://") || trimmed.toLowerCase().startsWith("https://")) {
            browseUrl(trimmed);
            return;
        }
        Path file = Paths.get(trimmed);
        if (!Files.exists(file) || !Files.isReadable(file)) {
            throw new IOException("File is missing or unreadable on disk: " + trimmed);
        }
        File targetFile = file.toAbsolutePath().toFile();
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
            Desktop.getDesktop().open(targetFile);
            return;
        }
        launchOsFallbackOpen(targetFile.getAbsolutePath());
    }

    @Override
    public void browseUrl(String url) throws IOException {
        if (url == null || url.isBlank()) {
            throw new IOException("URL cannot be blank.");
        }
        URI uri;
        try {
            uri = URI.create(url.trim());
        } catch (IllegalArgumentException ex) {
            throw new IOException("Malformed URL: " + url, ex);
        }
        String scheme = uri.getScheme();
        if ((!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) || uri.getHost() == null) {
            throw new IOException("Only valid HTTP/HTTPS URLs are permitted: " + url);
        }
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
            try {
                Desktop.getDesktop().browse(uri);
                return;
            } catch (IOException browseEx) {
                try {
                    launchOsFallbackOpen(uri.toString());
                    return;
                } catch (IOException fallbackEx) {
                    copyUrlToClipboardQuietly(url.trim());
                    throw new IOException("Browser dispatch failed; URL copied to clipboard: " + url, fallbackEx);
                }
            }
        }
        try {
            launchOsFallbackOpen(uri.toString());
        } catch (IOException fallbackEx) {
            copyUrlToClipboardQuietly(url.trim());
            throw new IOException("Browser dispatch failed; URL copied to clipboard: " + url, fallbackEx);
        }
    }

    private void copyUrlToClipboardQuietly(String url) {
        try {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(url), null);
        } catch (Exception ignored) {
        }
    }

    private void launchOsFallbackOpen(String target) throws IOException {
        String os = System.getProperty("os.name", "").toLowerCase();
        if (os.contains("win")) {
            new ProcessBuilder("explorer.exe", target).start();
        } else if (os.contains("mac")) {
            new ProcessBuilder("open", target).start();
        } else {
            new ProcessBuilder("xdg-open", target).start();
        }
    }
}
