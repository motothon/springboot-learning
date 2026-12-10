package com.motothon.learning.service;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import com.motothon.learning.dto.QuizGradeResponse;
import com.motothon.learning.dto.QuizGradeResponse.QuizGradeItem;
import com.motothon.learning.dto.QuizQuestionView;
import com.motothon.learning.dto.QuizSubmission;
import com.motothon.learning.dto.QuizSubmission.QuizAnswer;
import com.motothon.learning.lesson.LessonCatalog;
import com.motothon.learning.lesson.LessonId;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Service
public class QuizService {

    private static final String QUIZ_PATTERN = "classpath*:quizzes/*.json";
    private static final Pattern QUESTION_ID = Pattern.compile("^[a-z0-9]+(-[a-z0-9]+)*$");

    private final Map<LessonId, List<Question>> quizzes;

    @Autowired
    public QuizService(LessonCatalog catalog, JsonMapper mapper) {
        this(catalog, mapper, new PathMatchingResourcePatternResolver());
    }

    public QuizService(LessonCatalog catalog, JsonMapper mapper, ResourcePatternResolver resources) {
        this.quizzes = load(catalog, mapper, resources);
    }

    public List<QuizQuestionView> questions(LessonId id) {
        return stored(id).stream()
                .map(question -> new QuizQuestionView(question.id(), question.prompt(), question.choices()))
                .toList();
    }

    public QuizGradeResponse grade(LessonId id, QuizSubmission submission) {
        if (submission == null || submission.answers() == null) {
            throw new IllegalArgumentException("choice がありません");
        }
        Map<String, Question> byId = new HashMap<>();
        for (Question question : stored(id)) {
            byId.put(question.id(), question);
        }
        Map<String, Integer> selected = new LinkedHashMap<>();
        for (QuizAnswer answer : submission.answers()) {
            if (answer == null) {
                throw new IllegalArgumentException("choice がありません");
            }
            if (answer.id() == null || answer.id().isBlank()) {
                throw new IllegalArgumentException("問題 id がありません");
            }
            if (answer.choice() == null) {
                throw new IllegalArgumentException("choice がありません");
            }
            if (selected.put(answer.id(), answer.choice()) != null) {
                throw new IllegalArgumentException("同じ問題 id が2回あります");
            }
            Question question = byId.get(answer.id());
            if (question == null) {
                throw new IllegalArgumentException("問題 id がありません");
            }
            int choice = answer.choice();
            if (choice < 0 || choice >= question.choices().size()) {
                throw new IllegalArgumentException("選択肢の番号が範囲外です");
            }
        }
        List<QuizGradeItem> results = new ArrayList<>();
        int correctCount = 0;
        for (Question question : stored(id)) {
            Integer choice = selected.get(question.id());
            boolean correct = choice != null && choice == question.answer();
            if (correct) {
                correctCount++;
            }
            results.add(new QuizGradeItem(question.id(), correct, question.explanation()));
        }
        return new QuizGradeResponse(correctCount, stored(id).size(), results);
    }

    private List<Question> stored(LessonId id) {
        return quizzes.getOrDefault(id, List.of());
    }

    private static Map<LessonId, List<Question>> load(
            LessonCatalog catalog, JsonMapper mapper, ResourcePatternResolver resources) {
        Map<LessonId, List<Question>> loaded = new LinkedHashMap<>();
        for (Resource resource : quizFiles(resources)) {
            if (!resource.exists()) {
                continue;
            }
            RawQuestion[] raw = read(mapper, resource);
            LessonId lessonId = lessonId(catalog, resource);
            List<Question> questions = questions(raw);
            if (loaded.putIfAbsent(lessonId, questions) != null) {
                throw new IllegalStateException("クイズファイルが重複しています");
            }
        }
        return Map.copyOf(loaded);
    }

    private static Resource[] quizFiles(ResourcePatternResolver resources) {
        try {
            Resource[] found = resources.getResources(QUIZ_PATTERN);
            return found == null ? new Resource[0] : found;
        } catch (IOException | UncheckedIOException ex) {
            return new Resource[0];
        }
    }

    private static RawQuestion[] read(JsonMapper mapper, Resource resource) {
        try (InputStream input = resource.getInputStream()) {
            RawQuestion[] raw = mapper.readValue(input, RawQuestion[].class);
            if (raw == null) {
                throw new IllegalStateException("クイズの JSON を読めません");
            }
            return raw;
        } catch (IOException | JacksonException ex) {
            throw new IllegalStateException("クイズの JSON を読めません", ex);
        }
    }

    private static LessonId lessonId(LessonCatalog catalog, Resource resource) {
        String filename = resource.getFilename();
        if (filename == null || !filename.endsWith(".json")) {
            throw new IllegalStateException("レッスンがありません");
        }
        String stem = filename.substring(0, filename.length() - ".json".length());
        return LessonId.parse(stem)
                .filter(id -> catalog.find(id).isPresent())
                .orElseThrow(() -> new IllegalStateException("レッスンがありません"));
    }

    private static List<Question> questions(RawQuestion[] raw) {
        List<Question> questions = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (RawQuestion item : raw) {
            if (item == null) {
                throw new IllegalStateException("クイズの JSON を読めません");
            }
            Question question = question(item);
            if (!ids.add(question.id())) {
                throw new IllegalStateException("問題 id が重複しています");
            }
            questions.add(question);
        }
        return List.copyOf(questions);
    }

    private static Question question(RawQuestion raw) {
        if (raw.id() == null || !QUESTION_ID.matcher(raw.id()).matches()) {
            throw new IllegalStateException("問題 id が不正です");
        }
        if (blank(raw.prompt())) {
            throw new IllegalStateException("問題文が空です");
        }
        if (blank(raw.explanation())) {
            throw new IllegalStateException("解説が空です");
        }
        if (raw.choices() == null || raw.choices().size() < 2) {
            throw new IllegalStateException("選択肢が2つ未満です");
        }
        List<String> choices = new ArrayList<>();
        for (String choice : raw.choices()) {
            if (blank(choice)) {
                throw new IllegalStateException("選択肢が空です");
            }
            choices.add(choice);
        }
        if (raw.answer() == null || raw.answer() < 0 || raw.answer() >= choices.size()) {
            throw new IllegalStateException("正解の番号が範囲外です");
        }
        return new Question(raw.id(), raw.prompt(), List.copyOf(choices), raw.answer(), raw.explanation());
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private record Question(String id, String prompt, List<String> choices, int answer, String explanation) {
    }

    private record RawQuestion(String id, String prompt, List<String> choices, Integer answer, String explanation) {
    }
}
