package com.motothon.learning.lesson;

import java.util.List;

import com.motothon.learning.dto.TodoResponse;
import com.motothon.learning.dto.TodoSummary;
import com.motothon.learning.entity.Todo;
import org.springframework.stereotype.Component;

@Component
public class DtoAndEntityLesson implements Lesson {

    private static final LessonId ID = LessonId.parse("dto-and-entity").orElseThrow();

    @Override
    public LessonId id() {
        return ID;
    }

    @Override
    public int order() {
        return 6;
    }

    @Override
    public String title() {
        return "DTO とエンティティ";
    }

    @Override
    public String summary() {
        return "エンティティをそのまま返さず、DTO で API の形を決めます。";
    }

    @Override
    public List<Class<?>> sourceClasses() {
        return List.of(Todo.class, TodoResponse.class, TodoSummary.class);
    }
}
