package com.motothon.learning.controller;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.motothon.learning.dto.PracticeLogRequest;
import com.motothon.learning.dto.PracticeLogResponse;
import com.motothon.learning.service.PracticeLogService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
class PracticeLogControllerTest {

    private final MockMvc mockMvc;
    private final JsonMapper mapper;
    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @Autowired
    PracticeLogControllerTest(MockMvc mockMvc, JsonMapper mapper) {
        this.mockMvc = mockMvc;
        this.mapper = mapper;
    }

    @Test
    void createdLogReturns201BodyAndLocation() throws Exception {
        JsonNode body = created(post(Map.of("title", "Spring の勉強", "minutes", 25, "published", true)));
        assertEquals("Spring の勉強", body.get("title").asString());
        assertEquals(25, body.get("minutes").asInt());
        assertTrue(body.get("published").asBoolean());
    }

    @Test
    void unpublishedLogKeepsFalse() throws Exception {
        JsonNode body = created(post(Map.of("title", "下書き", "minutes", 1, "published", false)));
        assertEquals(1, body.get("minutes").asInt());
        assertFalse(body.get("published").asBoolean());
    }

    @Test
    void titleAndMinutesBoundsAreInclusive() throws Exception {
        JsonNode atMax = created(post(Map.of("title", "あ".repeat(40), "minutes", 180, "published", false)));
        assertEquals(40, atMax.get("title").asString().length());
        assertEquals(180, atMax.get("minutes").asInt());
        assertReason(post(Map.of("title", "あ".repeat(41), "minutes", 1, "published", false)), "title", "40文字までです");
        assertReason(post(Map.of("title", "", "minutes", 1, "published", false)), "title", "必須です");
        assertReason(post(Map.of("title", "メモ", "minutes", 0, "published", false)), "minutes", "1以上です");
        assertReason(post(Map.of("title", "メモ", "minutes", 181, "published", false)), "minutes", "180以下です");
    }

    @Test
    void omittedOrNullMinutesAreRequired() throws Exception {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("title", "メモ");
        fields.put("published", false);
        assertReason(post(fields), "minutes", "必須です");
        assertReason(postRaw("{\"title\":\"メモ\",\"minutes\":null,\"published\":false}"), "minutes", "必須です");
    }

    @Test
    void omittedOrNullPublishedIsFalse() throws Exception {
        JsonNode omitted = created(postRaw("{\"title\":\"pub-omitted\",\"minutes\":10}"));
        assertEquals("pub-omitted", omitted.get("title").asString());
        assertEquals(10, omitted.get("minutes").asInt());
        assertFalse(omitted.get("published").asBoolean());
        JsonNode absent = created(postRaw("{\"title\":\"pub-null\",\"minutes\":10,\"published\":null}"));
        assertFalse(absent.get("published").asBoolean());
    }

    @Test
    void missingPublishedDoesNotHideOtherRequiredFields() throws Exception {
        String onlyTitle = message(postRaw("{\"title\":\"only-title\"}"));
        assertTrue(onlyTitle.contains("minutes: 必須です"), onlyTitle);
        assertFalse(onlyTitle.contains("published"), onlyTitle);
        String empty = message(postRaw("{}"));
        assertTrue(empty.contains("title: 必須です"), empty);
        assertTrue(empty.contains("minutes: 必須です"), empty);
        assertFalse(empty.contains("published"), empty);
    }

    @Test
    void wrongJsonTypesNameTheExpectedKind() throws Exception {
        assertEquals("minutes: 数値ではありません",
                message(postRaw("{\"title\":\"メモ\",\"minutes\":\"abc\",\"published\":false}")));
        assertEquals("published: 真偽値ではありません",
                message(postRaw("{\"title\":\"メモ\",\"minutes\":1,\"published\":\"yes\"}")));
        assertEquals("title: 形が不正です",
                message(postRaw("{\"title\":{},\"minutes\":1,\"published\":false}")));
        assertEquals("minutes: 形が不正です",
                message(postRaw("{\"title\":\"メモ\",\"minutes\":{},\"published\":false}")));
        assertEquals("published: 形が不正です",
                message(postRaw("{\"title\":\"メモ\",\"minutes\":1,\"published\":[]}")));
        assertEquals("形が不正です", message(postRaw("{bad")));
        assertEquals("形が不正です", message(postRaw("null")));
        assertEquals("形が不正です", message(postRaw("[1]")));
        assertEquals("形が不正です", message(postRaw("1")));
    }

    @Test
    void validationErrorMatchesTheGreetingErrorShape() throws Exception {
        HttpResponse<String> greeting = http.send(HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + "/api/greetings/Ada?lang=fr")).build(), body());
        HttpResponse<String> invalid = post(Map.of("title", "", "minutes", 1, "published", false));
        assertEquals(keys(greeting), keys(invalid));
        assertFalse(type(invalid).contains("problem+json"), invalid.body());
    }

    @Test
    void pageShowsTheFormAndNotTheQuizAnswers() throws Exception {
        String html = mockMvc.perform(get("/lessons/post-and-valid"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-path=\"/api/practice-logs\"")))
                .andExpect(content().string(containsString("data-type=\"number\"")))
                .andExpect(content().string(containsString("data-type=\"boolean\"")))
                .andExpect(content().string(containsString("id=\"result\"")))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        JsonNode questions = mapper.readTree(Path.of("src/main/resources/quizzes/post-and-valid.json"));
        for (JsonNode question : questions) {
            assertFalse(html.contains(question.get("explanation").asString()));
        }
    }

    @Test
    void sourcesAreThePracticeLogTypes() throws Exception {
        mockMvc.perform(get("/api/lessons/post-and-valid/sources"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].className").value(PracticeLogController.class.getName()))
                .andExpect(jsonPath("$[0].source").value(source("src/main/java/com/motothon/learning/controller/PracticeLogController.java")))
                .andExpect(jsonPath("$[1].className").value(PracticeLogRequest.class.getName()))
                .andExpect(jsonPath("$[1].source").value(source("src/main/java/com/motothon/learning/dto/PracticeLogRequest.java")))
                .andExpect(jsonPath("$[2].className").value(PracticeLogResponse.class.getName()))
                .andExpect(jsonPath("$[2].source").value(source("src/main/java/com/motothon/learning/dto/PracticeLogResponse.java")))
                .andExpect(jsonPath("$[3].className").value(PracticeLogService.class.getName()))
                .andExpect(jsonPath("$[3].source").value(source("src/main/java/com/motothon/learning/service/PracticeLogService.java")));
    }

    @Test
    void quizGradesTheFileAnswers() throws Exception {
        JsonNode questions = mapper.readTree(Path.of("src/main/resources/quizzes/post-and-valid.json"));
        assertEquals(3, questions.size());
        HttpResponse<String> hidden = http.send(HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + "/api/lessons/post-and-valid/quiz")).build(), body());
        assertEquals(200, hidden.statusCode());
        for (JsonNode question : questions) {
            assertFalse(hidden.body().contains(question.get("explanation").asString()));
        }
        assertEquals(3, grade(questions, true).get("correctCount").asInt());
        assertEquals(0, grade(questions, false).get("correctCount").asInt());
    }

    private JsonNode grade(JsonNode questions, boolean correct) throws Exception {
        List<Map<String, Object>> answers = new ArrayList<>();
        for (JsonNode question : questions) {
            int choice = correct ? question.get("answer").asInt() : 0;
            answers.add(Map.of("id", question.get("id").asString(), "choice", choice));
        }
        HttpResponse<String> response = postRaw(mapper.writeValueAsString(Map.of("answers", answers)),
                "/api/lessons/post-and-valid/quiz/answers");
        assertEquals(200, response.statusCode(), response.body());
        return mapper.readTree(response.body());
    }

    private JsonNode created(HttpResponse<String> response) throws Exception {
        assertEquals(201, response.statusCode(), response.body());
        JsonNode body = mapper.readTree(response.body());
        String location = response.headers().firstValue("location").orElse("");
        assertTrue(location.endsWith("/api/practice-logs/" + body.get("id").asLong()), location);
        return body;
    }

    private void assertReason(HttpResponse<String> response, String field, String reason) throws Exception {
        JsonNode body = oldError(response);
        assertTrue(body.get("message").asString().contains(field), response.body());
        assertTrue(body.get("message").asString().contains(reason), response.body());
        assertTrue(body.get("path").asString().contains("/api/practice-logs"), response.body());
    }

    private String message(HttpResponse<String> response) throws Exception {
        return oldError(response).get("message").asString();
    }

    private JsonNode oldError(HttpResponse<String> response) throws Exception {
        assertEquals(400, response.statusCode(), response.body());
        assertTrue(type(response).contains("application/json"), type(response));
        assertFalse(type(response).contains("problem+json"), response.body());
        JsonNode body = mapper.readTree(response.body());
        assertEquals(List.of("error", "message", "path", "status", "timestamp"), keys(response));
        assertEquals(400, body.get("status").asInt());
        assertEquals("Bad Request", body.get("error").asString());
        assertFalse(body.get("timestamp").asString().isBlank());
        return body;
    }

    private HttpResponse<String> post(Map<String, Object> fields) throws Exception {
        return postRaw(mapper.writeValueAsString(fields), "/api/practice-logs");
    }

    private HttpResponse<String> postRaw(String json) throws Exception {
        return postRaw(json, "/api/practice-logs");
    }

    private HttpResponse<String> postRaw(String json, String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        return http.send(request, body());
    }

    private List<String> keys(HttpResponse<String> response) throws Exception {
        List<String> names = new ArrayList<>();
        mapper.readTree(response.body()).propertyNames().forEach(names::add);
        names.sort(null);
        return names;
    }

    private static String type(HttpResponse<String> response) {
        return response.headers().firstValue("content-type").orElse("");
    }

    private static HttpResponse.BodyHandler<String> body() {
        return HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8);
    }

    private static String source(String relative) throws Exception {
        return Files.readString(Path.of(relative), StandardCharsets.UTF_8).replace("\r\n", "\n");
    }
}
