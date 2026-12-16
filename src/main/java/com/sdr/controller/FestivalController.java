package com.sdr.controller;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import javax.servlet.http.HttpServletRequest;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.sdr.DTO.FestivalCardDTO;

@RestController
@RequestMapping("/api/festivals")
public class FestivalController {

    private static final String[] MONTH_FOLDERS = {
        "january", "feb", "march", "april", "may", "june",
        "july", "august", "sept", "october", "november", "december"
    };

    @GetMapping
    public List<FestivalCardDTO> getFestivalImages(
            @RequestParam int month,
            HttpServletRequest request) {

        // The calendar sends month indexes 0..11. Reject invalid input before
        // using it to select a filesystem directory.
        if (month < 0 || month >= MONTH_FOLDERS.length) {
            return Collections.emptyList();
        }

        String folder = MONTH_FOLDERS[month];
        String realPath = request.getServletContext()
                .getRealPath("/assets/festivals/" + folder);

        List<FestivalCardDTO> result = new ArrayList<>();
        if (realPath != null) {
            File directory = new File(realPath);
            if (directory.isDirectory()) {
                File[] files = directory.listFiles((dir, name) -> {
                    String lower = name.toLowerCase(java.util.Locale.ROOT);
                    return lower.endsWith(".jpg") || lower.endsWith(".png");
                });

                if (files != null) {
                    List<File> imageFiles = new ArrayList<>();
                    for (File file : files) {
                        if (file.isFile()) {
                            imageFiles.add(file);
                        }
                    }
                    Collections.shuffle(imageFiles);

                    for (int i = 0; i < Math.min(3, imageFiles.size()); i++) {
                        String fileName = imageFiles.get(i).getName();
                        String title = fileName
                                .replaceAll("(?i)\\.(jpg|png)$", "")
                                .replace("_", " ")
                                .toUpperCase(java.util.Locale.ROOT);

                        result.add(new FestivalCardDTO(
                                request.getContextPath() + "/assets/festivals/"
                                        + folder + "/" + fileName,
                                title));
                    }
                }
            }
        }

        while (result.size() < 3) {
            int index = result.size() + 1;
            result.add(new FestivalCardDTO(
                    request.getContextPath() + "/assets/festivals/default/default"
                            + index + ".jpg",
                    "Festival"));
        }

        return result;
    }
}
