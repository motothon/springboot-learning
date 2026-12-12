package com.motothon.learning.service;

import org.springframework.stereotype.Service;

@Service
public class ManualAuditPointService {

    private static final String CLASS_NAME = ManualAuditPointService.class.getSimpleName();
    private static final String RECORDING_METHOD = "manual";

    private final AuditLogStore auditLogs;
    private final MemberPointsStore memberPoints;

    public ManualAuditPointService(AuditLogStore auditLogs, MemberPointsStore memberPoints) {
        this.auditLogs = auditLogs;
        this.memberPoints = memberPoints;
    }

    public void grantPoints(String actor, String member, int points) {
        String action = PointsGrantSupport.grantAction(CLASS_NAME, actor, member, points);
        try {
            PointsGrantSupport.validatePoints(points);
            memberPoints.add(member, points);
            auditLogs.record(actor, action, "SUCCESS", null, RECORDING_METHOD);
        } catch (RuntimeException ex) {
            auditLogs.record(
                    actor,
                    action,
                    "FAILURE",
                    ex.getClass().getName(),
                    RECORDING_METHOD);
            throw ex;
        }
    }
}
