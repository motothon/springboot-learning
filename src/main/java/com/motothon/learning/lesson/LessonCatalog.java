package com.motothon.learning.lesson;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Component;

@Component
public class LessonCatalog {

    private final List<Lesson> lessons;

    public LessonCatalog(List<Lesson> lessons) {
        Set<LessonId> ids = new HashSet<>();
        Set<Integer> orders = new HashSet<>();
        for (Lesson lesson : lessons) {
            if (!ids.add(lesson.id())) {
                throw new IllegalStateException("Duplicate lesson id: " + lesson.id().value());
            }
            if (!orders.add(lesson.order())) {
                throw new IllegalStateException("Duplicate lesson order: " + lesson.order());
            }
        }
        this.lessons = lessons.stream()
                .sorted(Comparator.comparingInt(Lesson::order))
                .toList();
    }

    public List<Lesson> all() {
        return lessons;
    }

    public Optional<Lesson> find(LessonId id) {
        return lessons.stream()
                .filter(lesson -> lesson.id().equals(id))
                .findFirst();
    }
}
