package com.motothon.learning.lesson;

import java.util.Optional;
import java.util.regex.Pattern;

public record LessonId(String value) {

    private static final Pattern KEBAB = Pattern.compile("^[a-z0-9]+(-[a-z0-9]+)*$");

    public LessonId {
        if (!valid(value)) {
            throw new IllegalArgumentException("invalid lesson id");
        }
    }

    public static Optional<LessonId> parse(String raw) {
        if (!valid(raw)) {
            return Optional.empty();
        }
        return Optional.of(new LessonId(raw));
    }

    private static boolean valid(String raw) {
        if (raw == null || raw.contains("../") || raw.contains(".") || raw.contains("/")) {
            return false;
        }
        return KEBAB.matcher(raw).matches();
    }
}
