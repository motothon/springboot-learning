package com.motothon.learning.controller;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.motothon.learning.dto.TodoResponse;
import com.motothon.learning.dto.TodoSummary;
import com.motothon.learning.entity.Todo;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.RequestBuilder;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
class TodoControllerTest {

    private static final long MISSING_ID = 9_007L;
    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;
    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @Autowired
    TodoControllerTest(MockMvc mockMvc, JdbcTemplate jdbc) {
        this.mockMvc = mockMvc;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void emptyTodos() {
        jdbc.execute("delete from todos");
    }

    @Test
    void listIsAscendingByIdWhenInsertOrderIsNot() throws Exception {
        Instant createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
        jdbc.update(
                "insert into todos (id, title, done, created_at) values (?, ?, ?, ?)",
                20, "後", false, Timestamp.from(createdAt));
        jdbc.update(
                "insert into todos (id, title, done, created_at) values (?, ?, ?, ?)",
                10, "先", false, Timestamp.from(createdAt));

        mockMvc.perform(get("/api/todos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(10))
                .andExpect(jsonPath("$[0].title").value("先"))
                .andExpect(jsonPath("$[1].id").value(20))
                .andExpect(jsonPath("$[1].title").value("後"));
    }

    @Test
    void emptyListIsAnEmptyArray() throws Exception {
        mockMvc.perform(get("/api/todos"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void createReturnsTheItemAndListsItById() throws Exception {
        JsonNode first = created("牛乳を買う");
        JsonNode second = created("手紙を出す");
        assertTrue(first.get("id").asLong() < second.get("id").asLong());
        assertEquals("牛乳を買う", first.get("title").asString());
        assertFalse(first.get("done").asBoolean());
        assertTrue(first.get("createdAt").asString().contains("T"));
        assertFields(first);

        mockMvc.perform(get("/api/todos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(first.get("id").asLong()))
                .andExpect(jsonPath("$[0].title").value("牛乳を買う"))
                .andExpect(jsonPath("$[1].id").value(second.get("id").asLong()))
                .andExpect(jsonPath("$[1].title").value("手紙を出す"));

        mockMvc.perform(get("/api/todos/{id}", first.get("id").asLong()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("牛乳を買う"))
                .andExpect(jsonPath("$.createdAt").value(first.get("createdAt").asString()));
    }

    @Test
    void renameKeepsDoneAndCreatedAt() throws Exception {
        JsonNode created = created("下書き");
        mockMvc.perform(put("/api/todos/{id}/done", created.get("id").asLong()))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/todos/{id}", created.get("id").asLong())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(titleJson("清書")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("清書"))
                .andExpect(jsonPath("$.done").value(true))
                .andExpect(jsonPath("$.createdAt").value(created.get("createdAt").asString()))
                .andExpect(jsonPath("$.id").value(created.get("id").asLong()));
    }

    @Test
    void doneAndNotDoneSetTheFlag() throws Exception {
        long id = created("宿題").get("id").asLong();

        mockMvc.perform(put("/api/todos/{id}/done", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.done").value(true));
        mockMvc.perform(put("/api/todos/{id}/done", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.done").value(true));

        mockMvc.perform(delete("/api/todos/{id}/done", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.done").value(false))
                .andExpect(jsonPath("$.title").value("宿題"));
        mockMvc.perform(delete("/api/todos/{id}/done", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.done").value(false));
    }

    @Test
    void deleteReturnsNoContentAndTheItemIsGone() throws Exception {
        long id = created("捨てる").get("id").asLong();
        mockMvc.perform(delete("/api/todos/{id}", id))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        mockMvc.perform(get("/api/todos/{id}", id))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/todos"))
                .andExpect(content().json("[]"));
    }

    @Test
    void titleBoundaries() throws Exception {
        assertBadTitle("");
        assertBadTitle(" ");
        assertBadTitle("   ");
        assertBadTitle("\t");
        assertCreatedTitle("a");
        assertCreatedTitle("a".repeat(100));
        assertBadTitle("a".repeat(101));
    }

    @Test
    void nullOrEmptyBodyIsBadRequest() throws Exception {
        assertNullBodyRejected(postRaw("/api/todos", "null"));
        assertNullBodyRejected(postRaw("/api/todos", ""));
        long id = created("残す題名").get("id").asLong();
        assertNullBodyRejected(putRaw("/api/todos/" + id, "null"));
        assertNullBodyRejected(putRaw("/api/todos/" + id, ""));
        mockMvc.perform(get("/api/todos/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("残す題名"));
    }

    @Test
    void nullAndMissingTitleAreBadRequest() throws Exception {
        assertBadRaw("{\"title\":null}");
        assertBadRaw("{}");
    }

    @Test
    void renameTitleBoundaries() throws Exception {
        long id = created("元の題名").get("id").asLong();
        assertRenameRejected(id, "", "元の題名");
        assertRenameRejected(id, " ", "元の題名");
        assertRenameRejected(id, "\t", "元の題名");
        assertRenameRejected(id, "\n", "元の題名");
        assertRenameRejected(id, "\u3000", "元の題名");
        assertRenameRejected(id, "a".repeat(101), "元の題名");
        assertRenameRejectedRaw(id, "{\"title\":null}", "元の題名");
        assertRenameRejectedRaw(id, "{}", "元の題名");
        assertRenameAccepted(id, "a");
        assertRenameAccepted(id, "a".repeat(100));
    }

    @Test
    void missingIdIsNotFound() throws Exception {
        assertMissing(get("/api/todos/{id}", MISSING_ID));
        assertMissing(put("/api/todos/{id}", MISSING_ID)
                .contentType(MediaType.APPLICATION_JSON)
                .content(titleJson("ある")));
        assertMissing(put("/api/todos/{id}/done", MISSING_ID));
        assertMissing(delete("/api/todos/{id}/done", MISSING_ID));
        assertMissing(delete("/api/todos/{id}", MISSING_ID));
    }

    @Test
    void errorsUseTheGreetingShape() throws Exception {
        HttpResponse<String> greeting = http.send(getRaw("/api/greetings/Ada?lang=fr"), text());
        HttpResponse<String> badTitle = http.send(postRaw("/api/todos", titleJson("")), text());
        HttpResponse<String> missing = http.send(getRaw("/api/todos/" + MISSING_ID), text());
        assertEquals(400, badTitle.statusCode());
        assertEquals(404, missing.statusCode());
        assertEquals(fieldNames(greeting), fieldNames(badTitle));
        assertEquals(fieldNames(greeting), fieldNames(missing));
        assertTrue(badTitle.body().contains("title は1文字以上100文字以下です"));
        assertNotEquals(badTitle.body(), missing.body());
    }

    @Test
    void lessonPageOffersEveryTodoAction() throws Exception {
        MvcResult result = mockMvc.perform(get("/lessons/layers-and-di"))
                .andExpect(status().isOk())
                .andReturn();
        String html = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertAction(html, "一覧", "GET", "/api/todos", false);
        assertAction(html, "作成", "POST", "/api/todos", true);
        assertAction(html, "変更", "PUT", "/api/todos/{id}", true);
        assertAction(html, "完了", "PUT", "/api/todos/{id}/done", false);
        assertAction(html, "未完了", "DELETE", "/api/todos/{id}/done", false);
        assertAction(html, "削除", "DELETE", "/api/todos/{id}", false);
        assertTrue(html.contains("data-lesson-id=\"layers-and-di\""));
        assertTrue(html.contains("id=\"result\""));
        assertTrue(html.contains("id=\"quiz\""));
        assertTrue(html.contains("id=\"sources\""));
        assertTrue(html.contains("execute(form)"));
        assertFalse(html.contains("TodoRepository は JpaRepository"));
    }

    @Test
    void lessonSourcesAreTheThreeLayers() throws Exception {
        mockMvc.perform(get("/api/lessons/layers-and-di/sources"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].className").value(TodoController.class.getName()))
                .andExpect(jsonPath("$[0].source").value(source("src/main/java/com/motothon/learning/controller/TodoController.java")))
                .andExpect(jsonPath("$[1].className").value("com.motothon.learning.service.TodoService"))
                .andExpect(jsonPath("$[1].source").value(source("src/main/java/com/motothon/learning/service/TodoService.java")))
                .andExpect(jsonPath("$[2].className").value("com.motothon.learning.repository.TodoRepository"))
                .andExpect(jsonPath("$[2].source").value(source("src/main/java/com/motothon/learning/repository/TodoRepository.java")));
    }

    @Test
    void lessonQuizHidesAnswers() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/lessons/layers-and-di/quiz"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andReturn();
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode file = MAPPER.readTree(Path.of("src/main/resources/quizzes/layers-and-di.json").toFile());
        JsonNode view = MAPPER.readTree(body);
        assertEquals(3, file.size());
        for (int i = 0; i < file.size(); i++) {
            assertEquals(file.get(i).get("id").asString(), view.get(i).get("id").asString());
            assertFalse(body.contains(file.get(i).get("explanation").asString()));
            assertFalse(view.get(i).has("answer"));
            assertFalse(view.get(i).has("explanation"));
        }
    }

    @Test
    void summaryIsZeroWhenEmpty() throws Exception {
        assertSummary(0, 0, 0);
    }

    @Test
    void summaryCountsOneOpenAndDoesNotCaptureIdRoute() throws Exception {
        JsonNode created = created("牛乳を買う");
        assertFalse(created.get("done").asBoolean());
        assertSummary(1, 0, 1);
        mockMvc.perform(get("/api/todos/{id}", created.get("id").asLong()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("牛乳を買う"))
                .andExpect(jsonPath("$.done").value(false));
    }

    @Test
    void summaryCountsOneDone() throws Exception {
        long id = created("宿題").get("id").asLong();
        mockMvc.perform(put("/api/todos/{id}/done", id))
                .andExpect(status().isOk());
        assertSummary(1, 1, 0);
    }

    @Test
    void summaryCountsMixedDoneAndOpen() throws Exception {
        long first = created("完了1").get("id").asLong();
        long second = created("完了2").get("id").asLong();
        long third = created("完了3").get("id").asLong();
        created("未完了1");
        created("未完了2");
        created("未完了3");
        mockMvc.perform(put("/api/todos/{id}/done", first)).andExpect(status().isOk());
        mockMvc.perform(put("/api/todos/{id}/done", second)).andExpect(status().isOk());
        mockMvc.perform(put("/api/todos/{id}/done", third)).andExpect(status().isOk());
        assertSummary(6, 3, 3);
    }

    @Test
    void summaryCountsAfterDelete() throws Exception {
        long doneId = created("残す完了1").get("id").asLong();
        long otherDone = created("残す完了2").get("id").asLong();
        long thirdDone = created("残す完了3").get("id").asLong();
        long openId = created("捨てる未完了").get("id").asLong();
        created("残す未完了1");
        created("残す未完了2");
        mockMvc.perform(put("/api/todos/{id}/done", doneId)).andExpect(status().isOk());
        mockMvc.perform(put("/api/todos/{id}/done", otherDone)).andExpect(status().isOk());
        mockMvc.perform(put("/api/todos/{id}/done", thirdDone)).andExpect(status().isOk());
        assertSummary(6, 3, 3);

        mockMvc.perform(delete("/api/todos/{id}", openId))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/todos/{id}", openId))
                .andExpect(status().isNotFound());
        assertSummary(5, 3, 2);
    }

    @Test
    void dtoLessonPageOffersCreateFindAndSummary() throws Exception {
        MvcResult result = mockMvc.perform(get("/lessons/dto-and-entity"))
                .andExpect(status().isOk())
                .andReturn();
        String html = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertAction(html, "作成", "POST", "/api/todos", true);
        assertAction(html, "取得", "GET", "/api/todos/{id}", false);
        assertAction(html, "集計", "GET", "/api/todos/summary", false);
        assertTrue(html.contains("data-lesson-id=\"dto-and-entity\""));
        assertTrue(html.contains("id=\"result\""));
        assertTrue(html.contains("id=\"quiz\""));
        assertTrue(html.contains("id=\"sources\""));
        assertTrue(html.contains("event.preventDefault()"));
        assertTrue(html.contains("execute(form)"));
    }

    @Test
    void dtoLessonSourcesAreEntityResponseAndSummary() throws Exception {
        mockMvc.perform(get("/api/lessons/dto-and-entity/sources"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].className").value(Todo.class.getName()))
                .andExpect(jsonPath("$[0].source").value(source("src/main/java/com/motothon/learning/entity/Todo.java")))
                .andExpect(jsonPath("$[1].className").value(TodoResponse.class.getName()))
                .andExpect(jsonPath("$[1].source").value(source("src/main/java/com/motothon/learning/dto/TodoResponse.java")))
                .andExpect(jsonPath("$[2].className").value(TodoSummary.class.getName()))
                .andExpect(jsonPath("$[2].source").value(source("src/main/java/com/motothon/learning/dto/TodoSummary.java")));
    }

    @Test
    void dtoLessonQuizHidesAnswers() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/lessons/dto-and-entity/quiz"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andReturn();
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode file = MAPPER.readTree(Path.of("src/main/resources/quizzes/dto-and-entity.json").toFile());
        JsonNode view = MAPPER.readTree(body);
        assertEquals(3, file.size());
        assertFalse(body.contains("answer"));
        assertFalse(body.contains("explanation"));
        for (int i = 0; i < file.size(); i++) {
            assertEquals(file.get(i).get("id").asString(), view.get(i).get("id").asString());
            assertFalse(body.contains(file.get(i).get("explanation").asString()));
            assertFalse(view.get(i).has("answer"));
            assertFalse(view.get(i).has("explanation"));
        }
    }

    private void assertSummary(long total, long done, long open) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/todos/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(total))
                .andExpect(jsonPath("$.done").value(done))
                .andExpect(jsonPath("$.open").value(open))
                .andReturn();
        JsonNode body = MAPPER.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertEquals(body.get("done").asLong() + body.get("open").asLong(), body.get("total").asLong());
        assertEquals(total, body.get("total").asLong());
        assertEquals(done, body.get("done").asLong());
        assertEquals(open, body.get("open").asLong());
        List<String> names = new ArrayList<>();
        body.propertyNames().forEach(names::add);
        names.sort(null);
        assertEquals(List.of("done", "open", "total"), names);
    }

    private JsonNode created(String title) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(titleJson(title)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode body = MAPPER.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertTrue(result.getResponse().getHeader("Location").endsWith("/api/todos/" + body.get("id").asLong()));
        return body;
    }

    private void assertCreatedTitle(String title) throws Exception {
        mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(titleJson(title)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value(title))
                .andExpect(jsonPath("$.done").value(false));
    }

    private void assertRenameAccepted(long id, String title) throws Exception {
        mockMvc.perform(put("/api/todos/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(titleJson(title)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value(title));
    }

    private void assertRenameRejected(long id, String title, String unchanged) throws Exception {
        assertRenameRejectedRaw(id, titleJson(title), unchanged);
    }

    private void assertRenameRejectedRaw(long id, String json, String unchanged) throws Exception {
        HttpResponse<String> response = http.send(putRaw("/api/todos/" + id, json), text());
        assertEquals(400, response.statusCode(), json + " -> " + response.body());
        mockMvc.perform(get("/api/todos/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value(unchanged));
    }

    private void assertNullBodyRejected(HttpRequest request) throws Exception {
        HttpResponse<String> response = http.send(request, text());
        assertEquals(400, response.statusCode(), response.body());
        JsonNode body = MAPPER.readTree(response.body());
        assertEquals(400, body.get("status").asInt());
        assertEquals("Bad Request", body.get("error").asString());
        assertNotNull(body.get("timestamp"));
        assertNotNull(body.get("message"));
        assertTrue(body.get("path").asString().contains("/api/todos"), response.body());
        assertFalse(response.headers().firstValue("content-type").orElse("").contains("problem+json"), response.body());
    }

    private void assertBadTitle(String title) throws Exception {
        assertBadRaw(titleJson(title));
    }

    private void assertBadRaw(String json) throws Exception {
        HttpResponse<String> response = http.send(postRaw("/api/todos", json), text());
        assertEquals(400, response.statusCode(), response.body());
        JsonNode body = MAPPER.readTree(response.body());
        assertEquals(400, body.get("status").asInt());
        assertEquals("Bad Request", body.get("error").asString());
        assertNotNull(body.get("timestamp"));
        assertNotNull(body.get("message"));
        assertNotNull(body.get("path"));
        assertTrue(body.get("message").asString().contains("title は1文字以上100文字以下です"));
    }

    private void assertMissing(RequestBuilder request) throws Exception {
        mockMvc.perform(request).andExpect(status().isNotFound());
    }

    private static void assertAction(String html, String button, String method, String path, boolean body) {
        String form = formFor(html, button);
        assertEquals(method, attr(form, "data-method"), button);
        assertEquals(path, attr(form, "data-path"), button);
        assertEquals(body, form.contains("data-body=\"true\""), button);
    }

    private static String formFor(String html, String button) {
        String marker = ">" + button + "</button>";
        int buttonAt = html.indexOf(marker);
        assertTrue(buttonAt >= 0, button);
        int formStart = html.lastIndexOf("<form", buttonAt);
        int formEnd = html.indexOf("</form>", buttonAt);
        assertTrue(formStart >= 0 && formEnd > formStart, button);
        return html.substring(formStart, formEnd);
    }

    private static String attr(String form, String name) {
        String key = name + "=\"";
        int start = form.indexOf(key);
        assertTrue(start >= 0, form);
        int valueStart = start + key.length();
        int valueEnd = form.indexOf('"', valueStart);
        return form.substring(valueStart, valueEnd);
    }

    private static void assertFields(JsonNode item) {
        List<String> names = new ArrayList<>();
        item.propertyNames().forEach(names::add);
        names.sort(null);
        assertEquals(List.of("createdAt", "done", "id", "title"), names);
    }

    private List<String> fieldNames(HttpResponse<String> response) throws Exception {
        List<String> names = new ArrayList<>();
        MAPPER.readTree(response.body()).propertyNames().forEach(names::add);
        names.sort(null);
        return names;
    }

    private HttpRequest postRaw(String path, String json) {
        return jsonRequest(path, "POST", json);
    }

    private HttpRequest putRaw(String path, String json) {
        return jsonRequest(path, "PUT", json);
    }

    private HttpRequest jsonRequest(String path, String method, String json) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
    }

    private HttpRequest getRaw(String path) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).build();
    }

    private static HttpResponse.BodyHandler<String> text() {
        return HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8);
    }

    private static String titleJson(String title) throws Exception {
        return MAPPER.writeValueAsString(Map.of("title", title));
    }

    private static String source(String relative) throws Exception {
        return Files.readString(Path.of(relative), StandardCharsets.UTF_8).replace("\r\n", "\n");
    }
}
