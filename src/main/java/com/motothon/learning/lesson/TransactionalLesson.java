package com.motothon.learning.lesson;

import java.util.List;

import com.motothon.learning.controller.TransferController;
import com.motothon.learning.entity.Account;
import com.motothon.learning.service.TransferService;
import org.springframework.stereotype.Component;

@Component
public class TransactionalLesson implements Lesson {

    private static final LessonId ID = LessonId.parse("transactional").orElseThrow();

    @Override
    public LessonId id() {
        return ID;
    }

    @Override
    public int order() {
        return 7;
    }

    @Override
    public String title() {
        return "@Transactional（トランザクション）";
    }

    @Override
    public String summary() {
        return "送金を途中で失敗させたとき、全部取り消すか、途中まで残るかを比べます。";
    }

    @Override
    public List<Class<?>> sourceClasses() {
        return List.of(TransferService.class, TransferController.class, Account.class);
    }
}
