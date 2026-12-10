package com.motothon.learning.lesson;

import java.util.List;

public interface Lesson {

    LessonId id();

    int order();

    String title();

    String summary();

    List<Class<?>> sourceClasses();
}
