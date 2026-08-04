package com.crms.ui;

public class StudentMaterialRow {

    private final String title;
    private final String teacher;
    private final String file;
    private final String path;

    public StudentMaterialRow(String title, String teacher,
                              String file, String path) {
        this.title = title;
        this.teacher = teacher;
        this.file = file;
        this.path = path;
    }

    public String getTitle() { return title; }
    public String getTeacher() { return teacher; }
    public String getFile() { return file; }
    public String getPath() { return path; }
}