package com.motothon.learning.controller;

import java.util.List;

import com.motothon.learning.dto.SourceFile;
import com.motothon.learning.lesson.ClasspathSourceReader;
import com.motothon.learning.lesson.Lesson;
import com.motothon.learning.lesson.LessonCatalog;
import com.motothon.learning.lesson.LessonId;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class LessonSourceController {

    private final LessonCatalog catalog;
    private final ClasspathSourceReader sourceReader;

    public LessonSourceController(LessonCatalog catalog, ClasspathSourceReader sourceReader) {
        this.catalog = catalog;
        this.sourceReader = sourceReader;
    }

    @GetMapping("/api/lessons/{id}/sources")
    public List<SourceFile> sources(@PathVariable String id) {
        Lesson lesson = LessonId.parse(id)
                .flatMap(catalog::find)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return lesson.sourceClasses().stream()
                .map(type -> new SourceFile(type.getName(), sourceReader.read(type)))
                .toList();
    }
}
