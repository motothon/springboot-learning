package com.motothon.learning.lesson;

import java.util.List;

import com.motothon.learning.controller.TodoController;
import com.motothon.learning.repository.TodoRepository;
import com.motothon.learning.service.TodoService;
import org.springframework.stereotype.Component;

@Component
public class LayersAndDiLesson implements Lesson {

    private static final LessonId ID = LessonId.parse("layers-and-di").orElseThrow();

    @Override
    public LessonId id() {
        return ID;
    }

    @Override
    public int order() {
        return 5;
    }

    @Override
    public String title() {
        return "レイヤー構成と DI";
    }

    @Override
    public String summary() {
        return "コントローラ、サービス、リポジトリに役割を分けます。";
    }

    @Override
    public List<Class<?>> sourceClasses() {
        return List.of(TodoController.class, TodoService.class, TodoRepository.class);
    }
}
