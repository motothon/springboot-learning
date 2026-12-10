package com.motothon.learning.exception;

public class NicknameTakenException extends RuntimeException {

    private final String name;

    public NicknameTakenException(String name) {
        super(name);
        this.name = name;
    }

    public String name() {
        return name;
    }
}
