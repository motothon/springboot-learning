package com.motothon.learning.service;

import org.springframework.stereotype.Component;

@Component
public class AspectAuditPointProxy {

    private final AspectAuditPointService aspectPoints;

    public AspectAuditPointProxy(AspectAuditPointService aspectPoints) {
        this.aspectPoints = aspectPoints;
    }

    public void grantPointsViaProxy(String actor, String member, int points) {
        aspectPoints.grantPoints(actor, member, points);
    }
}
