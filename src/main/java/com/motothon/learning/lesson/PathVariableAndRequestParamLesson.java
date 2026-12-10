package com.motothon.learning.lesson;

import java.util.List;

import com.motothon.learning.controller.GreetingController;
import com.motothon.learning.dto.GreetingResponse;
import com.motothon.learning.service.GreetingService;
import org.springframework.stereotype.Component;

@Component
public class PathVariableAndRequestParamLesson implements Lesson {

    private static final LessonId ID = LessonId.parse("path-variable-and-request-param").orElseThrow();

    @Override
    public LessonId id() {
        return ID;
    }

    @Override
    public int order() {
        return 2;
    }

    @Override
    public String title() {
        return "@PathVariable と @RequestParam";
    }

    @Override
    public String summary() {
        return "パスの名前とクエリの lang で挨拶を変えます。";
    }

    @Override
    public List<Class<?>> sourceClasses() {
        return List.of(GreetingController.class, GreetingService.class, GreetingResponse.class);
    }
}
