package com.avb.closeout.controller;

import com.avb.closeout.model.ImportResult;
import com.avb.closeout.service.CloseoutImportService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@Controller
public class ImportController {

    private final CloseoutImportService importService;

    @Autowired
    public ImportController(CloseoutImportService importService) {
        this.importService = importService;
    }

    @GetMapping("/")
    public String uploadForm() {
        return "upload";
    }

    @PostMapping("/import")
    public String handleImport(@RequestParam("file") MultipartFile file,
                               Model model) {
        try {
            ImportResult result = importService.importFile(file);
            model.addAttribute("result", result);
            model.addAttribute("filename", file.getOriginalFilename());
            return "result";
        } catch (IllegalArgumentException e) {
            model.addAttribute("errorMessage", e.getMessage());
            return "upload";
        } catch (IOException e) {
            model.addAttribute("errorMessage",
                    "Failed to read file: " + e.getMessage());
            return "upload";
        } catch (Exception e) {
            model.addAttribute("errorMessage",
                    "Unexpected error: " + e.getMessage());
            return "upload";
        }
    }
}
