package com.example.mp3manager.model;

public class PreviewChangeItem {
    private final String fileName;
    private final String fieldName;
    private final String oldValue;
    private final String newValue;

    public PreviewChangeItem(String fileName, String fieldName, String oldValue, String newValue) {
        this.fileName = fileName;
        this.fieldName = fieldName;
        this.oldValue = oldValue == null ? "" : oldValue;
        this.newValue = newValue == null ? "" : newValue;
    }

    public String getFileName() { return fileName; }
    public String getFieldName() { return fieldName; }
    public String getOldValue() { return oldValue; }
    public String getNewValue() { return newValue; }
}
