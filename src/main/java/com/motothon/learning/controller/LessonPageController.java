package com.motothon.learning.controller;

import com.motothon.learning.lesson.Lesson;
import com.motothon.learning.lesson.LessonCatalog;
import com.motothon.learning.lesson.LessonId;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;

@Controller
public class LessonPageController {

    private final LessonCatalog catalog;

    public LessonPageController(LessonCatalog catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/lessons/{id}")
    public String page(@PathVariable String id, Model model) {
        Lesson lesson = LessonId.parse(id)
                .flatMap(catalog::find)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        model.addAttribute("lesson", lesson);
        return "lessons/" + lesson.id().value();
    }
}
