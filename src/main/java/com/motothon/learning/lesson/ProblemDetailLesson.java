package com.motothon.learning.lesson;

import java.util.List;

import com.motothon.learning.controller.NicknameController;
import com.motothon.learning.controller.NicknameExceptionHandler;
import com.motothon.learning.dto.NicknameRequest;
import com.motothon.learning.dto.NicknameResponse;
import com.motothon.learning.exception.NicknameTakenException;
import com.motothon.learning.service.NicknameService;
import org.springframework.stereotype.Component;

@Component
public class ProblemDetailLesson implements Lesson {

    private static final LessonId ID = LessonId.parse("problem-detail").orElseThrow();

    @Override
    public LessonId id() {
        return ID;
    }

    @Override
    public int order() {
        return 4;
    }

    @Override
    public String title() {
        return "@RestControllerAdvice と ProblemDetail";
    }

    @Override
    public String summary() {
        return "このコントローラだけが ProblemDetail を返します。";
    }

    @Override
    public List<Class<?>> sourceClasses() {
        return List.of(
                NicknameController.class,
                NicknameRequest.class,
                NicknameResponse.class,
                NicknameService.class,
                NicknameExceptionHandler.class,
                NicknameTakenException.class);
    }
}
