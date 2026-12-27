package com.example.naim.ingestion;

import com.example.naim.service.impl.DocumentParserServiceImpl.PageText;
import com.example.naim.service.impl.DocumentParserServiceImpl.ParsedDocument;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Component
public class PlainTextDocumentParser implements DocumentParser {

    @Override
    public boolean supports(String fileName) {
        if (fileName == null) return false;
        String lower = fileName.toLowerCase();
        return lower.endsWith(".txt") || lower.endsWith(".md");
    }

    @Override
    public ParsedDocument parse(MultipartFile file) throws IOException {
        String text = new String(file.getBytes(), StandardCharsets.UTF_8)
            .replaceAll("\\r\\n|\\r", "\n")
            .strip();
        List<PageText> pages = text.isBlank() ? List.of() : List.of(new PageText(1, text));
        return new ParsedDocument(text, 1, pages);
    }
}
