package com.crms.ui;

public class MaterialRow {

    private final String title;
    private final String file;

    public MaterialRow(String title, String file) {
        this.title = title;
        this.file = file;
    }

    public String getTitle() {
        return title;
    }

    public String getFile() {
        return file;
    }
}