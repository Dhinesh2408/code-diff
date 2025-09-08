package com.projectdiffer.model;

import java.util.List;

public class CompareResponse {
    public List<ItemStatus> structureDiff;
    public List<FileDiff> fileDiffs;

    public CompareResponse(List<ItemStatus> structureDiff, List<FileDiff> fileDiffs) {
        this.structureDiff = structureDiff;
        this.fileDiffs = fileDiffs;
    }

    public static class ItemStatus {
        public String path;
        public String status; // added, removed, modified, unchanged
        public String type;   // file, dir

        public ItemStatus(String path, String status, String type) {
            this.path = path;
            this.status = status;
            this.type = type;
        }
    }

    public static class FileDiff {
        public String path;
        public String status; // added, removed, modified, unchanged
        public String diff;   // optional unified diff text
        public String leftContent; // optional left content (text files under cap)
        public String rightContent; // optional right content (text files under cap)
        public boolean text; // true if considered text
        public boolean truncated; // true if content was truncated to cap

        public FileDiff(String path, String status, String diff) {
            this.path = path;
            this.status = status;
            this.diff = diff;
        }

        public FileDiff(String path, String status, String diff, String leftContent, String rightContent, boolean text, boolean truncated) {
            this.path = path;
            this.status = status;
            this.diff = diff;
            this.leftContent = leftContent;
            this.rightContent = rightContent;
            this.text = text;
            this.truncated = truncated;
        }
    }
}


