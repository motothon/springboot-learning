package com.motothon.learning.controller;

import com.motothon.learning.lesson.LessonCatalog;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    private final LessonCatalog catalog;

    public HomeController(LessonCatalog catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/")
    public String index(Model model) {
        model.addAttribute("lessons", catalog.all());
        return "index";
    }
}
