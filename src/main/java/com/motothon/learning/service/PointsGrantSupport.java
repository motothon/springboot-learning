package com.motothon.learning.service;

import com.motothon.learning.exception.InvalidPointsException;

public final class PointsGrantSupport {

    static final String GRANT_METHOD = "grantPoints";

    private PointsGrantSupport() {
    }

    public static void validatePoints(int points) {
        if (points < 1 || points > 1000) {
            throw new InvalidPointsException();
        }
    }

    public static String grantAction(String className, String actor, String member, int points) {
        return className + "." + GRANT_METHOD
                + "(actor=" + actor + ", member=" + member + ", points=" + points + ")";
    }
}
