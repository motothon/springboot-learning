package com.motothon.learning.service;

import java.io.FileNotFoundException;
import java.io.IOException;

import com.motothon.learning.lesson.LessonCatalog;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.io.support.ResourcePatternResolver;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class QuizServiceTest {

    private final LessonCatalog catalog;
    private final JsonMapper mapper;
    private final QuizService quizService;

    @Autowired
    QuizServiceTest(LessonCatalog catalog, JsonMapper mapper, QuizService quizService) {
        this.catalog = catalog;
        this.mapper = mapper;
        this.quizService = quizService;
    }

    @Test
    void quizServiceIsNotNull() {
        assertNotNull(quizService);
    }

    @Test
    void readsClasspathQuizPatternAndIgnoresMissingDirectory() {
        String[] seen = new String[1];
        ResourcePatternResolver resolver = new PathMatchingResourcePatternResolver() {
            @Override
            public Resource[] getResources(String locationPattern) throws IOException {
                seen[0] = locationPattern;
                throw new FileNotFoundException(locationPattern);
            }
        };
        assertNotNull(new QuizService(catalog, mapper, resolver));
        assertEquals("classpath*:quizzes/*.json", seen[0]);
    }

    @Test
    void skipsPhantomQuizResource() {
        ResourcePatternResolver resolver = new PathMatchingResourcePatternResolver() {
            @Override
            public Resource[] getResources(String locationPattern) {
                return new Resource[] {new ClassPathResource("quizzes/missing.json")};
            }
        };
        assertNotNull(new QuizService(catalog, mapper, resolver));
    }

    @Test
    void acceptsValidFileForKnownLesson() {
        assertNotNull(load("quiz-invalid/valid/get-and-rest-controller.json"));
    }

    @Test
    void rejectsOneChoice() {
        assertRejected("quiz-invalid/one-choice/get-and-rest-controller.json", "選択肢が2つ未満です");
    }

    @Test
    void rejectsAnswerEqualToChoiceCount() {
        assertRejected("quiz-invalid/answer-too-high/get-and-rest-controller.json", "正解の番号が範囲外です");
    }

    @Test
    void rejectsNegativeAnswer() {
        assertRejected("quiz-invalid/answer-negative/get-and-rest-controller.json", "正解の番号が範囲外です");
    }

    @Test
    void rejectsMissingAnswer() {
        assertRejected("quiz-invalid/missing-answer/get-and-rest-controller.json", "正解の番号が範囲外です");
    }

    @Test
    void rejectsDuplicateQuestionId() {
        assertRejected("quiz-invalid/duplicate-id/get-and-rest-controller.json", "問題 id が重複しています");
    }

    @Test
    void rejectsUnknownLessonFile() {
        assertRejected("quiz-invalid/unknown-lesson/no-such-lesson.json", "レッスンがありません");
    }

    @Test
    void rejectsMalformedJson() {
        assertRejected("quiz-invalid/malformed/get-and-rest-controller.json", "クイズの JSON を読めません");
    }

    @Test
    void rejectsBlankPrompt() {
        assertRejected("quiz-invalid/blank-prompt/get-and-rest-controller.json", "問題文が空です");
    }

    @Test
    void rejectsBlankChoice() {
        assertRejected("quiz-invalid/blank-choice/get-and-rest-controller.json", "選択肢が空です");
    }

    @Test
    void rejectsBlankExplanation() {
        assertRejected("quiz-invalid/blank-explanation/get-and-rest-controller.json", "解説が空です");
    }

    @Test
    void rejectsInvalidQuestionId() {
        assertRejected("quiz-invalid/bad-id/get-and-rest-controller.json", "問題 id が不正です");
    }

    private QuizService load(String path) {
        assertTrue(new ClassPathResource(path).exists(), path);
        ResourcePatternResolver resolver = new PathMatchingResourcePatternResolver() {
            @Override
            public Resource[] getResources(String locationPattern) {
                return new Resource[] {new ClassPathResource(path)};
            }
        };
        return new QuizService(catalog, mapper, resolver);
    }

    private void assertRejected(String path, String message) {
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> load(path));
        assertTrue(ex.getMessage().contains(message), ex.getMessage());
    }
}
