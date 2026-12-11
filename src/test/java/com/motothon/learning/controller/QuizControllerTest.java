package com.motothon.learning.controller;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.motothon.learning.lesson.Lesson;
import com.motothon.learning.lesson.LessonId;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
class QuizControllerTest {

    private static final String LESSON_ONE = "get-and-rest-controller";
    private static final String LESSON_TWO = "path-variable-and-request-param";

    private final MockMvc mockMvc;
    private final JsonMapper mapper;
    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @Autowired
    QuizControllerTest(MockMvc mockMvc, JsonMapper mapper) {
        this.mockMvc = mockMvc;
        this.mapper = mapper;
    }

    @Test
    void getReturnsPromptsWithoutAnswers() throws Exception {
        assertPublicQuiz(LESSON_ONE);
        assertPublicQuiz(LESSON_TWO);
    }

    @Test
    void lessonWithoutQuizFileReturnsEmptyArray() throws Exception {
        mockMvc.perform(get("/api/lessons/quizless-lesson/quiz"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void unknownLessonQuizIsNotFound() throws Exception {
        mockMvc.perform(get("/api/lessons/no-such-lesson/quiz"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/lessons/no-such-lesson/quiz/answers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answers\":[]}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void invalidLessonIdIsNotFound() throws Exception {
        for (String id : List.of("..", "a.b")) {
            MvcResult result = mockMvc.perform(get("/api/lessons/{id}/quiz", id)).andReturn();
            assertEquals(404, result.getResponse().getStatus(), id);
        }
    }

    @Test
    void allCorrectAnswersScoreThree() throws Exception {
        JsonNode questions = file(LESSON_ONE);
        JsonNode grade = grade(LESSON_ONE, all(questions, false));
        assertEquals(3, grade.get("correctCount").asInt());
        assertEquals(3, grade.get("questionCount").asInt());
        assertNoAnswerField(grade);
        for (int i = 0; i < questions.size(); i++) {
            JsonNode result = grade.get("results").get(i);
            assertEquals(questions.get(i).get("id").asString(), result.get("id").asString());
            assertTrue(result.get("correct").asBoolean());
            assertEquals(questions.get(i).get("explanation").asString(), result.get("explanation").asString());
        }
    }

    @Test
    void allWrongAnswersScoreZero() throws Exception {
        JsonNode grade = grade(LESSON_ONE, all(file(LESSON_ONE), true));
        assertEquals(0, grade.get("correctCount").asInt());
        assertEquals(3, grade.get("questionCount").asInt());
        for (JsonNode result : grade.get("results")) {
            assertFalse(result.get("correct").asBoolean());
        }
    }

    @Test
    void oneCorrectAnswerLeavesTheRestWrong() throws Exception {
        JsonNode questions = file(LESSON_TWO);
        JsonNode first = questions.get(0);
        JsonNode grade = grade(LESSON_TWO, List.of(answer(first.get("id").asString(), first.get("answer").asInt())));
        assertEquals(1, grade.get("correctCount").asInt());
        assertEquals(3, grade.get("questionCount").asInt());
        assertTrue(grade.get("results").get(0).get("correct").asBoolean());
        assertFalse(grade.get("results").get(1).get("correct").asBoolean());
        assertFalse(grade.get("results").get(2).get("correct").asBoolean());
        assertEquals(questions.get(2).get("explanation").asString(),
                grade.get("results").get(2).get("explanation").asString());
    }

    @Test
    void emptyAnswersScoreZeroAndStillExplain() throws Exception {
        JsonNode questions = file(LESSON_ONE);
        JsonNode grade = grade(LESSON_ONE, List.of());
        assertEquals(0, grade.get("correctCount").asInt());
        assertEquals(3, grade.get("questionCount").asInt());
        for (int i = 0; i < questions.size(); i++) {
            assertFalse(grade.get("results").get(i).get("correct").asBoolean());
            assertEquals(questions.get(i).get("explanation").asString(),
                    grade.get("results").get(i).get("explanation").asString());
        }
    }

    @Test
    void choiceZeroIsAcceptedWhenItIsCorrect() throws Exception {
        assertEquals(0, question(file(LESSON_ONE), "get-mapping").get("answer").asInt());
        assertEquals(0, question(file(LESSON_TWO), "path-variable").get("answer").asInt());
        assertTrue(result(grade(LESSON_ONE, List.of(answer("get-mapping", 0))), "get-mapping")
                .get("correct").asBoolean());
        assertTrue(result(grade(LESSON_TWO, List.of(answer("path-variable", 0))), "path-variable")
                .get("correct").asBoolean());
    }

    @Test
    void lastChoiceIndexIsAcceptedWhenItIsCorrect() throws Exception {
        JsonNode lessonOne = question(file(LESSON_ONE), "rest-controller-json");
        JsonNode lessonTwo = question(file(LESSON_TWO), "request-param");
        int lastOne = lessonOne.get("choices").size() - 1;
        int lastTwo = lessonTwo.get("choices").size() - 1;
        assertEquals(lastOne, lessonOne.get("answer").asInt());
        assertEquals(lastTwo, lessonTwo.get("answer").asInt());
        assertTrue(result(grade(LESSON_ONE, List.of(answer("rest-controller-json", lastOne))), "rest-controller-json")
                .get("correct").asBoolean());
        assertTrue(result(grade(LESSON_TWO, List.of(answer("request-param", lastTwo))), "request-param")
                .get("correct").asBoolean());
    }

    @Test
    void choiceEqualToChoiceCountIsBadRequest() throws Exception {
        int size = question(file(LESSON_ONE), "get-mapping").get("choices").size();
        assertProblem(postRaw(LESSON_ONE, submission(List.of(answer("get-mapping", size)))), "選択肢の番号が範囲外です");
    }

    @Test
    void negativeChoiceIsBadRequest() throws Exception {
        assertProblem(postRaw(LESSON_ONE, submission(List.of(answer("get-mapping", -1)))), "選択肢の番号が範囲外です");
    }

    @Test
    void unknownQuestionIdIsBadRequest() throws Exception {
        assertProblem(postRaw(LESSON_ONE, submission(List.of(answer("no-such-question", 0)))), "問題 id がありません");
    }

    @Test
    void duplicateQuestionIdIsBadRequest() throws Exception {
        assertProblem(postRaw(LESSON_ONE, submission(List.of(answer("get-mapping", 0), answer("get-mapping", 1)))),
                "同じ問題 id が2回あります");
    }

    @Test
    void brokenJsonIsBadRequest() throws Exception {
        HttpResponse<String> response = postRaw(LESSON_ONE, "{");
        JsonNode body = errorBody(response);
        assertFalse(body.get("message").asString().isBlank());
    }

    @Test
    void nullAnswerElementsAreBadRequest() throws Exception {
        for (String answers : List.of("[null]", "[0,null]", "[null,null,null]")) {
            HttpResponse<String> response = postRaw(LESSON_ONE, "{\"answers\":" + answers + "}");
            JsonNode body = errorBody(response);
            assertEquals(List.of("error", "message", "path", "status", "timestamp"), fieldNames(response));
            assertTrue(body.get("path").asString().contains("/quiz/answers"), response.body());
            assertFalse(contentType(response).contains("problem+json"), response.body());
        }
    }

    @Test
    void blankOrNullQuestionIdIsBadRequest() throws Exception {
        assertProblem(postRaw(LESSON_ONE, "{\"answers\":[{\"id\":null,\"choice\":0}]}"), "問題 id がありません");
        assertProblem(postRaw(LESSON_ONE, "{\"answers\":[{\"id\":\" \",\"choice\":0}]}"), "問題 id がありません");
    }

    @Test
    void missingChoiceIsBadRequest() throws Exception {
        assertProblem(postRaw(LESSON_ONE, "{}"), "choice がありません");
        assertProblem(postRaw(LESSON_ONE, "{\"answers\":[{\"id\":\"get-mapping\"}]}"), "choice がありません");
    }

    @Test
    void quizErrorUsesTheGreetingErrorShape() throws Exception {
        HttpRequest greeting = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/greetings/Ada?lang=fr"))
                .build();
        HttpResponse<String> greetingResponse = http.send(greeting, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        HttpResponse<String> quizResponse = postRaw(LESSON_ONE, submission(List.of(answer("get-mapping", -1))));
        assertEquals(fieldNames(greetingResponse), fieldNames(quizResponse));
    }

    @Test
    void lessonPageDoesNotContainExplanations() throws Exception {
        MvcResult result = mockMvc.perform(get("/lessons/get-and-rest-controller"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"quiz\"")))
                .andExpect(content().string(containsString("id=\"quiz-body\"")))
                .andExpect(content().string(containsString("id=\"quiz-score\"")))
                .andExpect(content().string(containsString("id=\"quiz-error\"")))
                .andReturn();
        String html = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        for (JsonNode question : file(LESSON_ONE)) {
            assertFalse(html.contains(question.get("explanation").asString()));
        }
    }

    @Test
    void sourceListDoesNotIncludeQuizClasses() throws Exception {
        mockMvc.perform(get("/api/lessons/get-and-rest-controller/sources"))
                .andExpect(jsonPath("$[*].className", not(hasItem(containsString("Quiz")))));
        mockMvc.perform(get("/api/lessons/path-variable-and-request-param/sources"))
                .andExpect(jsonPath("$[*].className", not(hasItem(containsString("Quiz")))));
    }

    private void assertPublicQuiz(String lessonId) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/lessons/{id}/quiz", lessonId))
                .andExpect(status().isOk())
                .andExpect(content().encoding("UTF-8"))
                .andReturn();
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode questions = file(lessonId + ".json");
        JsonNode view = mapper.readTree(body);
        assertEquals(questions.size(), view.size());
        for (int i = 0; i < questions.size(); i++) {
            assertEquals(questions.get(i).get("id").asString(), view.get(i).get("id").asString());
            assertEquals(questions.get(i).get("prompt").asString(), view.get(i).get("prompt").asString());
            assertEquals(questions.get(i).get("choices"), view.get(i).get("choices"));
            assertFalse(body.contains(questions.get(i).get("explanation").asString()));
        }
        assertNoSecretFields(view);
    }

    private JsonNode grade(String lessonId, List<Map<String, Object>> answers) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/lessons/{id}/quiz/answers", lessonId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(submission(answers)))
                .andExpect(status().isOk())
                .andReturn();
        return mapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> postRaw(String lessonId, String json) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(
                        "http://127.0.0.1:" + port + "/api/lessons/" + lessonId + "/quiz/answers"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private JsonNode errorBody(HttpResponse<String> response) throws Exception {
        assertEquals(400, response.statusCode(), response.body());
        JsonNode body = mapper.readTree(response.body());
        assertEquals(400, body.get("status").asInt());
        assertEquals("Bad Request", body.get("error").asString());
        assertNotNull(body.get("timestamp"));
        assertNotNull(body.get("message"));
        assertNotNull(body.get("path"));
        return body;
    }

    private void assertProblem(HttpResponse<String> response, String message) throws Exception {
        JsonNode body = errorBody(response);
        assertTrue(body.get("message").asString().contains(message), response.body());
    }

    private String submission(List<Map<String, Object>> answers) throws Exception {
        return mapper.writeValueAsString(Map.of("answers", answers));
    }

    private static List<Map<String, Object>> all(JsonNode questions, boolean wrong) {
        List<Map<String, Object>> answers = new ArrayList<>();
        for (JsonNode question : questions) {
            int answer = question.get("answer").asInt();
            int choice = wrong ? (answer + 1) % question.get("choices").size() : answer;
            answers.add(answer(question.get("id").asString(), choice));
        }
        return answers;
    }

    private static Map<String, Object> answer(String id, int choice) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", id);
        body.put("choice", choice);
        return body;
    }

    private JsonNode file(String name) throws Exception {
        String filename = name.endsWith(".json") ? name : name + ".json";
        return mapper.readTree(Path.of("src/main/resources/quizzes", filename));
    }

    private static String contentType(HttpResponse<String> response) {
        return response.headers().firstValue("content-type").orElse("");
    }

    private List<String> fieldNames(HttpResponse<String> response) throws Exception {
        List<String> names = new ArrayList<>();
        mapper.readTree(response.body()).propertyNames().forEach(names::add);
        names.sort(null);
        return names;
    }

    private static JsonNode question(JsonNode questions, String id) {
        for (JsonNode question : questions) {
            if (id.equals(question.get("id").asString())) {
                return question;
            }
        }
        throw new AssertionError(id);
    }

    private static JsonNode result(JsonNode grade, String id) {
        for (JsonNode result : grade.get("results")) {
            if (id.equals(result.get("id").asString())) {
                return result;
            }
        }
        throw new AssertionError(id);
    }

    private static void assertNoSecretFields(JsonNode node) {
        if (node.isObject()) {
            for (String secret : List.of("answer", "explanation", "correct")) {
                assertFalse(node.has(secret), secret);
            }
            node.properties().forEach(entry -> assertNoSecretFields(entry.getValue()));
        } else if (node.isArray()) {
            node.forEach(QuizControllerTest::assertNoSecretFields);
        }
    }

    private static void assertNoAnswerField(JsonNode node) {
        if (node.isObject()) {
            assertFalse(node.has("answer"));
            node.properties().forEach(entry -> assertNoAnswerField(entry.getValue()));
        } else if (node.isArray()) {
            node.forEach(QuizControllerTest::assertNoAnswerField);
        }
    }

    @TestConfiguration
    static class QuizlessLessonConfiguration {

        @Bean
        Lesson quizlessLesson() {
            return new Lesson() {
                @Override
                public LessonId id() {
                    return LessonId.parse("quizless-lesson").orElseThrow();
                }

                @Override
                public int order() {
                    return 90;
                }

                @Override
                public String title() {
                    return "クイズなし";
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
}
