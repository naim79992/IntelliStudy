package com.example.naim.ingestion;

import com.example.naim.service.impl.DocumentParserServiceImpl.ParsedDocument;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@Component
@RequiredArgsConstructor
public class DocumentParserFactory {

    private final List<DocumentParser> parsers;

    public ParsedDocument parse(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File is empty");
        }
        String fileName = file.getOriginalFilename();
        return parsers.stream()
            .filter(p -> p.supports(fileName))
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Unsupported file type: " + fileName))
            .parse(file);
    }
}
