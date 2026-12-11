package com.motothon.learning.controller;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.motothon.learning.dto.NicknameRequest;
import com.motothon.learning.dto.NicknameResponse;
import com.motothon.learning.exception.NicknameTakenException;
import com.motothon.learning.service.NicknameService;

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
class NicknameControllerTest {

    private final MockMvc mockMvc;
    private final JsonMapper mapper;
    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @Autowired
    NicknameControllerTest(MockMvc mockMvc, JsonMapper mapper) {
        this.mockMvc = mockMvc;
        this.mapper = mapper;
    }

    @Test
    void createdNicknameReturns201AndCanBeRead() throws Exception {
        JsonNode created = created(post(Map.of("name", "Ada", "rank", 3)));
        assertEquals("Ada", created.get("name").asString());
        assertEquals(3, created.get("rank").asInt());
        HttpResponse<String> loaded = fetch("/api/nicknames/" + created.get("id").asLong());
        assertEquals(200, loaded.statusCode(), loaded.body());
        assertEquals(created, mapper.readTree(loaded.body()));
    }

    @Test
    void nameAndRankBoundsAreInclusive() throws Exception {
        JsonNode atMax = created(post(Map.of("name", "a".repeat(20), "rank", 5)));
        assertEquals(20, atMax.get("name").asString().length());
        assertEquals(5, atMax.get("rank").asInt());
        created(post(Map.of("name", "rank-min", "rank", 1)));
        assertDetail(post(Map.of("name", "b".repeat(21), "rank", 3)), 400, "/problems/invalid-nickname", "name");
        assertDetail(post(Map.of("name", "b".repeat(21), "rank", 3)), 400, "/problems/invalid-nickname", "20文字までです");
        assertDetail(post(Map.of("name", "", "rank", 3)), 400, "/problems/invalid-nickname", "必須です");
        assertDetail(post(Map.of("name", "low", "rank", 0)), 400, "/problems/invalid-nickname", "rank");
        assertDetail(post(Map.of("name", "low", "rank", 0)), 400, "/problems/invalid-nickname", "1以上です");
        assertDetail(post(Map.of("name", "high", "rank", 6)), 400, "/problems/invalid-nickname", "5以下です");
    }

    @Test
    void sameNameIsConflict() throws Exception {
        String json = mapper.writeValueAsString(Map.of("name", "taken", "rank", 2));
        assertEquals(201, postRaw(json).statusCode());
        JsonNode problem = problem(postRaw(json), 409);
        assertEquals("/problems/nickname-taken", problem.get("type").asString());
        assertTrue(problem.get("detail").asString().contains("taken"), problem.toString());
        assertEquals("/api/nicknames", problem.get("instance").asString());
    }

    @Test
    void missingIdIsNotFoundProblem() throws Exception {
        JsonNode problem = problem(fetch("/api/nicknames/0"), 404);
        assertEquals("/problems/nickname-not-found", problem.get("type").asString());
        assertEquals("/api/nicknames/0", problem.get("instance").asString());
        assertEquals("id 0 はありません", problem.get("detail").asString());
    }

    @Test
    void nonNumericIdStaysOnTheOldJson() throws Exception {
        oldError(fetch("/api/nicknames/abc"), 400);
    }

    @Test
    void nonNumericRankIsProblemJson() throws Exception {
        JsonNode problem = problem(postRaw("{\"name\":\"bad-rank\",\"rank\":\"abc\"}"), 400);
        assertEquals("/problems/invalid-nickname", problem.get("type").asString());
        assertTrue(problem.get("detail").asString().contains("JSON"), problem.toString());
    }

    @Test
    void existingErrorsStayOnTheOldJson() throws Exception {
        HttpResponse<String> greeting = fetch("/api/greetings/Ada?lang=fr");
        JsonNode greetingBody = oldError(greeting, 400);
        assertTrue(greetingBody.get("message").asString().contains("lang は ja か en です"), greeting.body());
        HttpResponse<String> quiz = fetch("/api/lessons/no-such-lesson/quiz");
        JsonNode quizBody = oldError(quiz, 404);
        assertEquals("Not Found", quizBody.get("error").asString());
    }

    @Test
    void pageShowsTheFormAndNotTheQuizAnswers() throws Exception {
        String html = mockMvc.perform(get("/lessons/problem-detail"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-path=\"/api/nicknames\"")))
                .andExpect(content().string(containsString("data-type=\"number\"")))
                .andExpect(content().string(containsString("409")))
                .andExpect(content().string(containsString("id=\"result\"")))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        JsonNode questions = mapper.readTree(Path.of("src/main/resources/quizzes/problem-detail.json"));
        for (JsonNode question : questions) {
            assertFalse(html.contains(question.get("explanation").asString()));
        }
    }

    @Test
    void sourcesAreTheNicknameTypes() throws Exception {
        mockMvc.perform(get("/api/lessons/problem-detail/sources"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(6)))
                .andExpect(jsonPath("$[0].className").value(NicknameController.class.getName()))
                .andExpect(jsonPath("$[0].source").value(source("src/main/java/com/motothon/learning/controller/NicknameController.java")))
                .andExpect(jsonPath("$[1].className").value(NicknameRequest.class.getName()))
                .andExpect(jsonPath("$[1].source").value(source("src/main/java/com/motothon/learning/dto/NicknameRequest.java")))
                .andExpect(jsonPath("$[2].className").value(NicknameResponse.class.getName()))
                .andExpect(jsonPath("$[2].source").value(source("src/main/java/com/motothon/learning/dto/NicknameResponse.java")))
                .andExpect(jsonPath("$[3].className").value(NicknameService.class.getName()))
                .andExpect(jsonPath("$[3].source").value(source("src/main/java/com/motothon/learning/service/NicknameService.java")))
                .andExpect(jsonPath("$[4].className").value(NicknameExceptionHandler.class.getName()))
                .andExpect(jsonPath("$[4].source").value(source("src/main/java/com/motothon/learning/controller/NicknameExceptionHandler.java")))
                .andExpect(jsonPath("$[5].className").value(NicknameTakenException.class.getName()))
                .andExpect(jsonPath("$[5].source").value(source("src/main/java/com/motothon/learning/exception/NicknameTakenException.java")));
    }

    @Test
    void quizGradesTheFileAnswers() throws Exception {
        JsonNode questions = mapper.readTree(Path.of("src/main/resources/quizzes/problem-detail.json"));
        assertEquals(3, questions.size());
        assertEquals(3, grade(questions, true).get("correctCount").asInt());
        assertEquals(0, grade(questions, false).get("correctCount").asInt());
    }

    private JsonNode grade(JsonNode questions, boolean correct) throws Exception {
        List<Map<String, Object>> answers = new ArrayList<>();
        for (JsonNode question : questions) {
            int choice = correct ? question.get("answer").asInt() : 0;
            answers.add(Map.of("id", question.get("id").asString(), "choice", choice));
        }
        HttpRequest request = HttpRequest.newBuilder(
                        URI.create("http://127.0.0.1:" + port + "/api/lessons/problem-detail/quiz/answers"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        mapper.writeValueAsString(Map.of("answers", answers)), StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response = http.send(request, body());
        assertEquals(200, response.statusCode(), response.body());
        return mapper.readTree(response.body());
    }

    private void assertDetail(HttpResponse<String> response, int status, String type, String text) throws Exception {
        JsonNode problem = problem(response, status);
        assertEquals(type, problem.get("type").asString());
        assertTrue(problem.get("detail").asString().contains(text), response.body());
    }

    private JsonNode created(HttpResponse<String> response) throws Exception {
        assertEquals(201, response.statusCode(), response.body());
        JsonNode body = mapper.readTree(response.body());
        String location = response.headers().firstValue("location").orElse("");
        assertTrue(location.endsWith("/api/nicknames/" + body.get("id").asLong()), location);
        return body;
    }

    private JsonNode problem(HttpResponse<String> response, int status) throws Exception {
        assertEquals(status, response.statusCode(), response.body());
        assertTrue(type(response).contains("application/problem+json"), type(response) + " " + response.body());
        JsonNode body = mapper.readTree(response.body());
        assertEquals(status, body.get("status").asInt());
        for (String field : List.of("type", "title", "detail", "instance")) {
            assertTrue(body.hasNonNull(field) && !body.get(field).asString().isBlank(), response.body());
        }
        return body;
    }

    private JsonNode oldError(HttpResponse<String> response, int status) throws Exception {
        assertEquals(status, response.statusCode(), response.body());
        assertTrue(type(response).contains("application/json"), type(response));
        assertFalse(type(response).contains("problem+json"), response.body());
        JsonNode body = mapper.readTree(response.body());
        List<String> names = new ArrayList<>();
        body.propertyNames().forEach(names::add);
        names.sort(null);
        assertEquals(List.of("error", "message", "path", "status", "timestamp"), names, response.body());
        assertEquals(status, body.get("status").asInt());
        return body;
    }

    private HttpResponse<String> post(Map<String, Object> fields) throws Exception {
        return postRaw(mapper.writeValueAsString(fields));
    }

    private HttpResponse<String> postRaw(String json) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/nicknames"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        return http.send(request, body());
    }

    private HttpResponse<String> fetch(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).build(), body());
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
