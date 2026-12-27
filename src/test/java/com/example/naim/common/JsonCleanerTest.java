package com.example.naim.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class JsonCleanerTest {

    @Test
    void stripMarkdownFencesRemovesCodeBlockMarkers() {
        String raw = "```json\n{\"a\": 1}\n```";
        assertEquals("{\"a\": 1}", JsonCleaner.stripMarkdownFences(raw));
    }

    @Test
    void extractJsonArrayReturnsArraySubstring() {
        String raw = "Here is the output:\n```json\n[{\"q\":\"test\"}]\n```";
        assertEquals("[{\"q\":\"test\"}]", JsonCleaner.extractJsonArray(raw));
    }

    @Test
    void extractJsonArrayReturnsEmptyArrayWhenMissing() {
        assertEquals("[]", JsonCleaner.extractJsonArray("no json here"));
    }
}
