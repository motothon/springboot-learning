package com.motothon.learning.dto;

public enum AuditPointStyle {
    MANUAL("manual"),
    ASPECT("aspect");

    private final String queryValue;

    AuditPointStyle(String queryValue) {
        this.queryValue = queryValue;
    }

    public String queryValue() {
        return queryValue;
    }

    public static AuditPointStyle fromQuery(String value) {
        for (AuditPointStyle style : values()) {
            if (style.queryValue.equals(value)) {
                return style;
            }
        }
        throw new IllegalArgumentException("style は manual か aspect です");
    }
}
