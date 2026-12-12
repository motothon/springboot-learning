package com.motothon.learning.audit;

import com.motothon.learning.service.AspectAuditPointService;
import com.motothon.learning.service.AuditLogStore;
import com.motothon.learning.service.PointsGrantSupport;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class AuditLoggingAspect {

    private static final String RECORDING_METHOD = "aspect";

    private final AuditLogStore auditLogs;

    public AuditLoggingAspect(AuditLogStore auditLogs) {
        this.auditLogs = auditLogs;
    }

    @Around("@annotation(com.motothon.learning.audit.Audited)")
    public Object aroundAudited(ProceedingJoinPoint joinPoint) throws Throwable {
        String actor = (String) joinPoint.getArgs()[0];
        String member = (String) joinPoint.getArgs()[1];
        int points = (Integer) joinPoint.getArgs()[2];
        String action = PointsGrantSupport.grantAction(
                AspectAuditPointService.class.getSimpleName(), actor, member, points);
        try {
            Object result = joinPoint.proceed();
            auditLogs.record(actor, action, "SUCCESS", null, RECORDING_METHOD);
            return result;
        } catch (Throwable ex) {
            auditLogs.record(actor, action, "FAILURE", ex.getClass().getName(), RECORDING_METHOD);
            throw ex;
        }
    }
}
