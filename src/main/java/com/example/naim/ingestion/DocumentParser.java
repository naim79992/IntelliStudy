package com.example.naim.ingestion;

import com.example.naim.service.impl.DocumentParserServiceImpl.ParsedDocument;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

public interface DocumentParser {
    boolean supports(String fileName);
    ParsedDocument parse(MultipartFile file) throws IOException;
}
