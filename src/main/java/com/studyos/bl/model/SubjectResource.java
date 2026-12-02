package com.studyos.bl.model;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;

public class SubjectResource {
    private int resourceId;
    private int subjectId;
    private String label;
    private String categoryTag;
    private String canonicalPath;
    private String fileExtension;

    public SubjectResource() {
    }

    public SubjectResource(int resourceId, int subjectId, String label, String categoryTag, String canonicalPath, String fileExtension) {
        this.resourceId = resourceId;
        this.subjectId = subjectId;
        this.label = label;
        this.categoryTag = categoryTag;
        this.canonicalPath = canonicalPath;
        this.fileExtension = fileExtension;
    }

    public boolean isWebReference() {
        if (canonicalPath == null) {
            return false;
        }
        String lower = canonicalPath.trim().toLowerCase();
        return lower.startsWith("http://") || lower.startsWith("https://");
    }

    public boolean verifyDiskReadability() {
        if (canonicalPath == null || canonicalPath.isBlank()) {
            return false;
        }
        if (isWebReference()) {
            try {
                URI uri = URI.create(canonicalPath.trim());
                return uri.getHost() != null && !uri.getHost().isBlank();
            } catch (IllegalArgumentException ex) {
                return false;
            }
        }
        try {
            Path path = Paths.get(canonicalPath.trim());
            return Files.exists(path) && Files.isReadable(path);
        } catch (InvalidPathException | SecurityException ex) {
            return false;
        }
    }

    public int getResourceId() {
        return resourceId;
    }

    public void setResourceId(int resourceId) {
        this.resourceId = resourceId;
    }

    public int getSubjectId() {
        return subjectId;
    }

    public void setSubjectId(int subjectId) {
        this.subjectId = subjectId;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public String getCategoryTag() {
        return categoryTag;
    }

    public void setCategoryTag(String categoryTag) {
        this.categoryTag = categoryTag;
    }

    public String getCanonicalPath() {
        return canonicalPath;
    }

    public void setCanonicalPath(String canonicalPath) {
        this.canonicalPath = canonicalPath;
    }

    public String getFileExtension() {
        return fileExtension;
    }

    public void setFileExtension(String fileExtension) {
        this.fileExtension = fileExtension;
    }
}
