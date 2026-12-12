package com.motothon.learning.service;

import com.motothon.learning.audit.Audited;
import org.springframework.stereotype.Service;

@Service
public class AspectAuditPointService {

    private static final String CLASS_NAME = AspectAuditPointService.class.getSimpleName();

    private final MemberPointsStore memberPoints;

    public AspectAuditPointService(MemberPointsStore memberPoints) {
        this.memberPoints = memberPoints;
    }

    @Audited
    public void grantPoints(String actor, String member, int points) {
        PointsGrantSupport.validatePoints(points);
        memberPoints.add(member, points);
    }

    public void grantPointsViaSelf(String actor, String member, int points) {
        grantPoints(actor, member, points);
    }
}
