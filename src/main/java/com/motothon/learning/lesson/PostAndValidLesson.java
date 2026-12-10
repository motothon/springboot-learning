package com.motothon.learning.lesson;

import java.util.List;

import com.motothon.learning.controller.PracticeLogController;
import com.motothon.learning.dto.PracticeLogRequest;
import com.motothon.learning.dto.PracticeLogResponse;
import com.motothon.learning.service.PracticeLogService;
import org.springframework.stereotype.Component;

@Component
public class PostAndValidLesson implements Lesson {

    private static final LessonId ID = LessonId.parse("post-and-valid").orElseThrow();

    @Override
    public LessonId id() {
        return ID;
    }

    @Override
    public int order() {
        return 3;
    }

    @Override
    public String title() {
        return "POST と @Valid";
    }

    @Override
    public String summary() {
        return "JSON を POST し、@Valid で検査します。";
    }

    @Override
    public List<Class<?>> sourceClasses() {
        return List.of(
                PracticeLogController.class,
                PracticeLogRequest.class,
                PracticeLogResponse.class,
                PracticeLogService.class);
    }
}
