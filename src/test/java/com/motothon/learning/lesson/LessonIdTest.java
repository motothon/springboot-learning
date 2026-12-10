package com.motothon.learning.lesson;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LessonIdTest {

    @Test
    void acceptsKebabCaseDigitsAndHyphens() {
        assertEquals("get-and-rest-controller", parsed("get-and-rest-controller"));
        assertEquals("1", parsed("1"));
        assertEquals("lesson-2", parsed("lesson-2"));
    }

    @Test
    void rejectsValuesOutsideTheKebabBoundary() {
        List<String> rejected = List.of(
                "",
                "Get-Basics",
                "-leading",
                "trailing-",
                "double--hyphen",
                "a.b",
                "a/b",
                "..",
                "../etc/passwd");
        for (String raw : rejected) {
            assertTrue(LessonId.parse(raw).isEmpty(), () -> "rejected '" + raw + "'");
        }
        assertTrue(LessonId.parse(null).isEmpty(), "null");
    }

    private static String parsed(String raw) {
        return LessonId.parse(raw).orElseThrow().value();
    }
}
