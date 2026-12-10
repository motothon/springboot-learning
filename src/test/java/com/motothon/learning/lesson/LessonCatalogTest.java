package com.motothon.learning.lesson;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LessonCatalogTest {

    @Test
    void sortsLessonsGivenInReverseOrder() {
        Lesson later = lesson("path-variable-and-request-param", 2);
        Lesson earlier = lesson("get-and-rest-controller", 1);
        List<Lesson> ordered = new LessonCatalog(List.of(later, earlier)).all();
        assertEquals(List.of(1, 2), ordered.stream().map(Lesson::order).toList());
        assertEquals("get-and-rest-controller", ordered.get(0).id().value());
        assertEquals("path-variable-and-request-param", ordered.get(1).id().value());
    }

    private static Lesson lesson(String id, int order) {
        return new Lesson() {
            @Override
            public LessonId id() {
                return LessonId.parse(id).orElseThrow();
            }

            @Override
            public int order() {
                return order;
            }

            @Override
            public String title() {
                return id;
            }

            @Override
            public String summary() {
                return "";
            }

            @Override
            public List<Class<?>> sourceClasses() {
                return List.of();
            }
        };
    }
}
