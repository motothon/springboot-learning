package com.motothon.learning.dto;

public enum TransferMode {

    TRANSACTIONAL("transactional"),
    NONE("none"),
    CHECKED("checked");

    private final String queryValue;

    TransferMode(String queryValue) {
        this.queryValue = queryValue;
    }

    public static TransferMode fromQuery(String raw) {
        for (TransferMode mode : values()) {
            if (mode.queryValue.equals(raw)) {
                return mode;
            }
        }
        throw new IllegalArgumentException("mode は transactional、none、checked のいずれかです");
    }
}
