package com.motothon.learning.lesson;

import java.util.List;

import com.motothon.learning.audit.AuditLoggingAspect;
import com.motothon.learning.audit.Audited;
import com.motothon.learning.service.AspectAuditPointService;
import com.motothon.learning.service.ManualAuditPointService;
import org.springframework.stereotype.Component;

@Component
public class AuditLogAopLesson implements Lesson {

    private static final LessonId ID = LessonId.parse("audit-log-aop").orElseThrow();

    @Override
    public LessonId id() {
        return ID;
    }

    @Override
    public int order() {
        return 8;
    }

    @Override
    public String title() {
        return "監査ログと AOP";
    }

    @Override
    public String summary() {
        return "ポイント付与の記録を、手書きと @Aspect の横取りで比べます。";
    }

    @Override
    public List<Class<?>> sourceClasses() {
        return List.of(
                ManualAuditPointService.class,
                AspectAuditPointService.class,
                AuditLoggingAspect.class,
                Audited.class);
    }
}
