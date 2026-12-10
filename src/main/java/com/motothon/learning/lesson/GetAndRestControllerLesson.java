package com.motothon.learning.lesson;

import java.util.List;

import com.motothon.learning.controller.HelloController;
import com.motothon.learning.dto.HelloResponse;
import com.motothon.learning.service.HelloService;
import org.springframework.stereotype.Component;

@Component
public class GetAndRestControllerLesson implements Lesson {

    private static final LessonId ID = LessonId.parse("get-and-rest-controller").orElseThrow();

    @Override
    public LessonId id() {
        return ID;
    }

    @Override
    public int order() {
        return 1;
    }

    @Override
    public String title() {
        return "GET と @RestController";
    }

    @Override
    public String summary() {
        return "既存の GET /api/hello を呼び出します。";
    }

    @Override
    public List<Class<?>> sourceClasses() {
        return List.of(HelloController.class, HelloService.class, HelloResponse.class);
    }
}
