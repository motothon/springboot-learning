package com.motothon.learning.service;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.List;

import com.motothon.learning.dto.QuizSubmission;
import com.motothon.learning.dto.QuizSubmission.QuizAnswer;
import com.motothon.learning.lesson.LessonCatalog;
import com.motothon.learning.lesson.LessonId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ByteArrayResource;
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

    @Test
    void rejectsNullJsonDocument() {
        assertRejected("quiz-invalid/null-json/get-and-rest-controller.json", "クイズの JSON を読めません");
    }

    @Test
    void rejectsNullQuestionElement() {
        assertRejected("quiz-invalid/null-element/get-and-rest-controller.json", "クイズの JSON を読めません");
    }

    @Test
    void rejectsNullQuestionId() {
        assertRejected("quiz-invalid/null-id/get-and-rest-controller.json", "問題 id が不正です");
    }

    @Test
    void rejectsNullChoices() {
        assertRejected("quiz-invalid/null-choices/get-and-rest-controller.json", "選択肢が2つ未満です");
    }

    @Test
    void rejectsNullPrompt() {
        assertRejected("quiz-invalid/null-prompt/get-and-rest-controller.json", "問題文が空です");
    }

    @Test
    void rejectsTwoQuizFilesForTheSameLesson() {
        Resource file = new ClassPathResource("quiz-invalid/valid/get-and-rest-controller.json");
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> loadResources(file, file));
        assertTrue(ex.getMessage().contains("クイズファイルが重複しています"), ex.getMessage());
    }

    @Test
    void treatsANullResourceListAsNoQuizzes() {
        ResourcePatternResolver resolver = new PathMatchingResourcePatternResolver() {
            @Override
            public Resource[] getResources(String locationPattern) {
                return null;
            }
        };
        QuizService loaded = new QuizService(catalog, mapper, resolver);
        LessonId id = LessonId.parse("get-and-rest-controller").orElseThrow();
        assertEquals(List.of(), loaded.questions(id));
    }

    @Test
    void rejectsQuizResourceWithoutAFilename() throws IOException {
        Resource resource = new ByteArrayResource(validQuizBytes());
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> loadResources(resource));
        assertTrue(ex.getMessage().contains("レッスンがありません"), ex.getMessage());
    }

    @Test
    void rejectsQuizResourceWhoseNameDoesNotEndWithJson() throws IOException {
        Resource resource = new ByteArrayResource(validQuizBytes()) {
            @Override
            public String getFilename() {
                return "get-and-rest-controller.quiz";
            }
        };
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> loadResources(resource));
        assertTrue(ex.getMessage().contains("レッスンがありません"), ex.getMessage());
    }

    @Test
    void nullSubmissionIsRejected() {
        LessonId id = LessonId.parse("get-and-rest-controller").orElseThrow();
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> quizService.grade(id, null));
        assertEquals("choice がありません", ex.getMessage());
    }

    @Test
    void nullAnswerListIsRejected() {
        LessonId id = LessonId.parse("get-and-rest-controller").orElseThrow();
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> quizService.grade(id, new QuizSubmission(null)));
        assertEquals("choice がありません", ex.getMessage());
    }

    @Test
    void blankQuestionIdIsRejectedBeforeAMissingChoice() {
        LessonId id = LessonId.parse("get-and-rest-controller").orElseThrow();
        for (String questionId : List.of(" ", "", "\t")) {
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> quizService.grade(id, new QuizSubmission(List.of(new QuizAnswer(questionId, null)))));
            assertEquals("問題 id がありません", ex.getMessage());
        }
    }

    private QuizService load(String path) {
        assertTrue(new ClassPathResource(path).exists(), path);
        return loadResources(new ClassPathResource(path));
    }

    private QuizService loadResources(Resource... resources) {
        ResourcePatternResolver resolver = new PathMatchingResourcePatternResolver() {
            @Override
            public Resource[] getResources(String locationPattern) {
                return resources;
            }
        };
        return new QuizService(catalog, mapper, resolver);
    }

    private static byte[] validQuizBytes() throws IOException {
        return new ClassPathResource("quiz-invalid/valid/get-and-rest-controller.json").getContentAsByteArray();
    }

    private void assertRejected(String path, String message) {
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> load(path));
        assertTrue(ex.getMessage().contains(message), ex.getMessage());
    }
}
