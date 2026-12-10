package com.motothon.fixtures;

import com.motothon.learning.controller.HomeController;
import com.motothon.learning.lesson.LessonCatalog;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.Import;

@SpringBootConfiguration
@EnableAutoConfiguration
@Import({HomeController.class, LessonCatalog.class})
public class EmptyLessonConfiguration {
}
