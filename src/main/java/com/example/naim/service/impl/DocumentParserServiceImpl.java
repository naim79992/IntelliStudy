package com.example.naim.service.impl;

import com.example.naim.ingestion.DocumentParser;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Service
public class DocumentParserServiceImpl implements DocumentParser {

    public record PageText(int pageNumber, String text) {}

    public record ParsedDocument(String text, int pageCount, List<PageText> pages) {}

    @Override
    public boolean supports(String fileName) {
        return fileName != null && fileName.toLowerCase().endsWith(".pdf");
    }

    @Override
    public ParsedDocument parse(MultipartFile file) throws IOException {
        validatePdfSignature(file);
        return parsePdf(file);
    }

    private void validatePdfSignature(MultipartFile file) throws IOException {
        byte[] header = new byte[5];
        try (var is = file.getInputStream()) {
            int read = is.read(header);
            if (read < 5 || !"%PDF-".equals(new String(header))) {
                throw new IllegalArgumentException("Invalid PDF file signature");
            }
        }
    }

    public ParsedDocument parsePdf(MultipartFile file) throws IOException {
        try (PDDocument doc = Loader.loadPDF(file.getBytes())) {
            int totalPages = doc.getNumberOfPages();
            PDFTextStripper stripper = new PDFTextStripper();
            List<PageText> pages = new ArrayList<>(totalPages);
            StringBuilder fullText = new StringBuilder();

            for (int page = 1; page <= totalPages; page++) {
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                String pageText = normalize(stripper.getText(doc));
                if (!pageText.isBlank()) {
                    pages.add(new PageText(page, pageText));
                    if (!fullText.isEmpty()) {
                        fullText.append("\n\n");
                    }
                    fullText.append(pageText);
                }
            }
            return new ParsedDocument(fullText.toString(), totalPages, pages);
        }
    }

    private String normalize(String raw) {
        return raw.replaceAll("\\r\\n|\\r", "\n")
                  .replaceAll("[ \\t]+", " ")
                  .strip();
    }
}
