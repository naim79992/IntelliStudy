package com.example.naim.common;

public final class JsonCleaner {

    private JsonCleaner() {}

    public static String stripMarkdownFences(String raw) {
        if (raw == null) return "";
        return raw.replaceAll("```json\\s*", "").replaceAll("```\\s*", "").strip();
    }

    public static String extractJsonArray(String raw) {
        String cleaned = stripMarkdownFences(raw);
        int start = cleaned.indexOf('[');
        int end = cleaned.lastIndexOf(']');
        return (start != -1 && end > start) ? cleaned.substring(start, end + 1) : "[]";
    }
}
