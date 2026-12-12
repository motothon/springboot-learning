package com.motothon.learning.dto;

public record AuditGrantResult(String actor, String member, int points, int memberPoints) {
}
