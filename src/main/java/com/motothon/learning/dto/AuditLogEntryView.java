package com.motothon.learning.dto;

import java.time.Instant;

public record AuditLogEntryView(
        String actor,
        Instant recordedAt,
        String action,
        String result,
        String exceptionClass,
        String recordingMethod) {
}
