package com.swift.fileclient2.controller;

import com.swift.fileclient2.service.FileService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
@Slf4j
public class FileUploadController {

    private final FileService fileService;

    @GetMapping("/")
    public String index(Model model) {
        model.addAttribute("message", "Select files to upload");
        model.addAttribute("allowedExtensions", new String[]{".zip", ".yml", ".yaml", ".json"});
        return "index";
    }

    @PostMapping("/upload")
    public String uploadFile(@RequestParam("file") MultipartFile file,
                             RedirectAttributes redirectAttributes) {
        if (file.isEmpty()) {
            redirectAttributes.addFlashAttribute("message", "Please select a file to upload");
            return "redirect:/";
        }

        try {
            log.info("Uploading file: {} (Size: {} bytes)",
                    file.getOriginalFilename(), file.getSize());

            ResponseEntity<String> response = fileService.uploadFile(file);

            if (response.getStatusCode().is2xxSuccessful()) {
                redirectAttributes.addFlashAttribute("message",
                        String.format("File '%s' uploaded successfully!", file.getOriginalFilename()));
                redirectAttributes.addFlashAttribute("success", true);
                redirectAttributes.addFlashAttribute("serverResponse", response.getBody());
            } else {
                redirectAttributes.addFlashAttribute("message",
                        String.format("Failed to upload '%s'. Server returned: %s",
                                file.getOriginalFilename(), response.getStatusCode()));
                redirectAttributes.addFlashAttribute("success", false);
            }
        } catch (Exception e) {
            log.error("Error uploading file", e);
            redirectAttributes.addFlashAttribute("message",
                    String.format("Error uploading '%s': %s",
                            file.getOriginalFilename(), e.getMessage()));
            redirectAttributes.addFlashAttribute("success", false);
        }

        return "redirect:/";
    }

    @GetMapping("/health")
    @ResponseBody
    public String healthCheck() {
        return "File Client is running";
    }
}