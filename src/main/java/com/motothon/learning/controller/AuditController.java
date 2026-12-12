package com.motothon.learning.controller;

import java.util.List;

import com.motothon.learning.dto.AuditCallMode;
import com.motothon.learning.dto.AuditGrantResult;
import com.motothon.learning.dto.AuditLogEntryView;
import com.motothon.learning.dto.AuditPointStyle;
import com.motothon.learning.exception.InvalidPointsException;
import com.motothon.learning.service.AspectAuditPointProxy;
import com.motothon.learning.service.AspectAuditPointService;
import com.motothon.learning.service.AuditLogStore;
import com.motothon.learning.service.ManualAuditPointService;
import com.motothon.learning.service.MemberPointsStore;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class AuditController {

    private final ManualAuditPointService manualPoints;
    private final AspectAuditPointService aspectPoints;
    private final AspectAuditPointProxy aspectProxy;
    private final AuditLogStore auditLogs;
    private final MemberPointsStore memberPoints;

    public AuditController(
            ManualAuditPointService manualPoints,
            AspectAuditPointService aspectPoints,
            AspectAuditPointProxy aspectProxy,
            AuditLogStore auditLogs,
            MemberPointsStore memberPoints) {
        this.manualPoints = manualPoints;
        this.aspectPoints = aspectPoints;
        this.aspectProxy = aspectProxy;
        this.auditLogs = auditLogs;
        this.memberPoints = memberPoints;
    }

    @GetMapping("/api/audit/logs")
    public List<AuditLogEntryView> logs() {
        return auditLogs.listOldestFirst();
    }

    @PostMapping("/api/audit/reset")
    public void reset() {
        auditLogs.clear();
        memberPoints.clear();
    }

    @PostMapping("/api/audit/points")
    public AuditGrantResult grantPoints(
            @RequestParam String style,
            @RequestParam String actor,
            @RequestParam String member,
            @RequestParam int points) {
        AuditPointStyle pointStyle = parseStyle(style);
        return dispatchGrant(pointStyle, actor, member, points);
    }

    @PostMapping("/api/audit/points/via")
    public AuditGrantResult grantPointsVia(
            @RequestParam String call,
            @RequestParam String actor,
            @RequestParam String member,
            @RequestParam int points) {
        AuditCallMode callMode = parseCall(call);
        try {
            switch (callMode) {
                case SELF -> aspectPoints.grantPointsViaSelf(actor, member, points);
                case PROXY -> aspectProxy.grantPointsViaProxy(actor, member, points);
            }
        } catch (InvalidPointsException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }
        return result(actor, member, points);
    }

    private AuditGrantResult dispatchGrant(AuditPointStyle style, String actor, String member, int points) {
        try {
            switch (style) {
                case MANUAL -> manualPoints.grantPoints(actor, member, points);
                case ASPECT -> aspectPoints.grantPoints(actor, member, points);
            }
        } catch (InvalidPointsException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }
        return result(actor, member, points);
    }

    private AuditGrantResult result(String actor, String member, int points) {
        return new AuditGrantResult(actor, member, points, memberPoints.get(member));
    }

    private static AuditPointStyle parseStyle(String style) {
        try {
            return AuditPointStyle.fromQuery(style);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }
    }

    private static AuditCallMode parseCall(String call) {
        try {
            return AuditCallMode.fromQuery(call);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }
    }
}
