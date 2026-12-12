package com.motothon.learning.dto;

public enum AuditCallMode {
    SELF("self"),
    PROXY("proxy");

    private final String queryValue;

    AuditCallMode(String queryValue) {
        this.queryValue = queryValue;
    }

    public String queryValue() {
        return queryValue;
    }

    public static AuditCallMode fromQuery(String value) {
        for (AuditCallMode mode : values()) {
            if (mode.queryValue.equals(value)) {
                return mode;
            }
        }
        throw new IllegalArgumentException("call は self か proxy です");
    }
}
