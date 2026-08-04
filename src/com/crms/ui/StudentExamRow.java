package com.crms.ui;

public class StudentExamRow {

    private final String title;
    private final String file;
    private final String path;

    public StudentExamRow(String title, String file, String path) {
        this.title = title;
        this.file = file;
        this.path = path;
    }

    public String getTitle() {
        return title;
    }

    public String getFile() {
        return file;
    }

    public String getPath() {
        return path;
    }
}