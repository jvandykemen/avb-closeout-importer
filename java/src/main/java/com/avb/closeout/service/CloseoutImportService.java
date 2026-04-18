package com.avb.closeout.service;

import com.avb.closeout.model.ImportResult;
import com.avb.closeout.repository.CloseoutRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;

@Service
public class CloseoutImportService {

    private static final Logger log =
            LoggerFactory.getLogger(CloseoutImportService.class);

    private final ExcelParserService parser;
    private final CloseoutRepository repo;

    @Autowired
    public CloseoutImportService(ExcelParserService parser,
                                 CloseoutRepository repo) {
        this.parser = parser;
        this.repo = repo;
    }

    public ImportResult importFile(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("No file was uploaded.");
        }
        String filename = file.getOriginalFilename();
        if (filename == null || !filename.toLowerCase().endsWith(".xlsx")) {
            throw new IllegalArgumentException(
                    "Only .xlsx files are supported (got: " + filename + ")");
        }

        ImportResult result;
        try (InputStream in = file.getInputStream()) {
            result = parser.parse(in);
        }

        if (result.getRecords().isEmpty()) {
            log.info("No valid records parsed from {}", filename);
            return result;
        }

        try {
            int count = repo.upsertAll(result.getRecords());
            result.setImportedCount(count);
            log.info("Imported {} records from {}", count, filename);
        } catch (DataAccessException e) {
            log.error("Database error importing {}", filename, e);
            result.setDatabaseError(friendlyDbError(e));
        }

        return result;
    }

    private String friendlyDbError(DataAccessException e) {
        Throwable root = e;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        return root.getMessage();
    }
}
