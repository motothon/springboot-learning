package com.motothon.learning.exception;

public class InvalidPointsException extends RuntimeException {

    public static final String MESSAGE = "ポイントは 1 以上 1000 以下にしてください";

    public InvalidPointsException() {
        super(MESSAGE);
    }
}
