package com.motothon.learning.controller;

import java.util.List;

import com.motothon.learning.dto.QuizGradeResponse;
import com.motothon.learning.dto.QuizQuestionView;
import com.motothon.learning.dto.QuizSubmission;
import com.motothon.learning.lesson.LessonCatalog;
import com.motothon.learning.lesson.LessonId;
import com.motothon.learning.service.QuizService;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class QuizController {

    private final LessonCatalog catalog;
    private final QuizService quizzes;

    public QuizController(LessonCatalog catalog, QuizService quizzes) {
        this.catalog = catalog;
        this.quizzes = quizzes;
    }

    @GetMapping("/api/lessons/{id}/quiz")
    public List<QuizQuestionView> quiz(@PathVariable String id) {
        return quizzes.questions(lesson(id));
    }

    @PostMapping("/api/lessons/{id}/quiz/answers")
    public QuizGradeResponse answers(@PathVariable String id, @RequestBody QuizSubmission submission) {
        try {
            return quizzes.grade(lesson(id), submission);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }
    }

    private LessonId lesson(String id) {
        return LessonId.parse(id)
                .flatMap(catalog::find)
                .map(found -> found.id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
