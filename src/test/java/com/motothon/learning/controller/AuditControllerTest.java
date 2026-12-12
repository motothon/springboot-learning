package com.motothon.learning.controller;

import java.lang.reflect.Constructor;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Instant;

import com.motothon.learning.audit.AuditLoggingAspect;
import com.motothon.learning.audit.Audited;
import com.motothon.learning.dto.AuditCallMode;
import com.motothon.learning.dto.AuditPointStyle;
import com.motothon.learning.exception.InvalidPointsException;
import com.motothon.learning.service.AspectAuditPointService;
import com.motothon.learning.service.AuditLogStore;
import com.motothon.learning.service.ManualAuditPointService;
import com.motothon.learning.service.MemberPointsStore;
import com.motothon.learning.service.PointsGrantSupport;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
class AuditControllerTest {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private final MockMvc mockMvc;
    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @Autowired
    AuditControllerTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    @BeforeEach
    void resetAudit() throws Exception {
        mockMvc.perform(post("/api/audit/reset")).andExpect(status().isOk());
    }

    @Test
    void manualAndAspectRecordSameDetailsExceptRecordingMethod() throws Exception {
        grant("manual", "alice", "m1", 120);
        JsonNode manualLog = soleLog();
        mockMvc.perform(post("/api/audit/reset")).andExpect(status().isOk());

        grant("aspect", "alice", "m1", 120);
        JsonNode aspectLog = soleLog();

        assertEquals("manual", manualLog.get("recordingMethod").asString());
        assertEquals("aspect", aspectLog.get("recordingMethod").asString());
        assertLogFieldsEqualExceptRecordingMethod(manualLog, aspectLog);
    }

    @Test
    void aspectPointServiceDoesNotDependOnAuditLogStore() throws Exception {
        Constructor<AspectAuditPointService> ctor = AspectAuditPointService.class.getDeclaredConstructor(
                MemberPointsStore.class);
        assertEquals(1, ctor.getParameterCount());
        assertFalse(containsType(AspectAuditPointService.class, AuditLogStore.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"manual", "aspect"})
    void zeroPointsIsBadRequestAndRecordsFailure(String style) throws Exception {
        HttpResponse<String> response = grantRequest(style, "operator", "m1", 0);
        assertEquals(400, response.statusCode());
        JsonNode error = MAPPER.readTree(response.body());
        assertEquals(InvalidPointsException.MESSAGE, error.get("message").asString());

        JsonNode log = soleLog();
        assertEquals("FAILURE", log.get("result").asString());
        assertEquals(InvalidPointsException.class.getName(), log.get("exceptionClass").asString());
        assertEquals(style, log.get("recordingMethod").asString());

        JsonNode after = grant("manual", "operator", "m1", 30);
        assertEquals(30, after.get("memberPoints").asInt());
    }

    @ParameterizedTest
    @CsvSource({"1", "1000"})
    void boundaryPointsSucceed(String points) throws Exception {
        assertGrantAccepted("aspect", "op", "m1", Integer.parseInt(points));
    }

    @ParameterizedTest
    @CsvSource({"0", "1001", "-1"})
    void outOfRangePointsAreBadRequestWithoutChangingBalance(int points) throws Exception {
        JsonNode seeded = grant("manual", "op", "m9", 80);
        assertEquals(80, seeded.get("memberPoints").asInt());
        mockMvc.perform(post("/api/audit/reset")).andExpect(status().isOk());
        grant("manual", "op", "m9", 80);

        HttpResponse<String> response = grantRequest("aspect", "op", "m9", points);
        assertEquals(400, response.statusCode());

        JsonNode after = grant("manual", "op", "m9", 1);
        assertEquals(81, after.get("memberPoints").asInt());

        JsonNode log = findLog("aspect", "FAILURE");
        assertNotNull(log.get("exceptionClass").asString());
    }

    @Test
    void auditEnumsRejectNullAndUnknownValues() {
        assertEquals(AuditPointStyle.MANUAL, AuditPointStyle.fromQuery("manual"));
        assertEquals(AuditPointStyle.ASPECT, AuditPointStyle.fromQuery("aspect"));
        assertEquals(AuditCallMode.SELF, AuditCallMode.fromQuery("self"));
        assertEquals(AuditCallMode.PROXY, AuditCallMode.fromQuery("proxy"));
        assertThrows(IllegalArgumentException.class, () -> AuditPointStyle.fromQuery(null));
        assertThrows(IllegalArgumentException.class, () -> AuditPointStyle.fromQuery("x"));
        assertThrows(IllegalArgumentException.class, () -> AuditCallMode.fromQuery(null));
        assertThrows(IllegalArgumentException.class, () -> AuditCallMode.fromQuery("x"));
    }

    @Test
    void logsListOldestFirstWithRecordedAtAndFixedAction() throws Exception {
        String actor = "alice";
        String member = "m1";
        int points = 120;
        grant("manual", actor, member, points);
        grant("aspect", actor, member, points);

        MvcResult response = mockMvc.perform(get("/api/audit/logs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andReturn();
        JsonNode logs = MAPPER.readTree(response.getResponse().getContentAsString(StandardCharsets.UTF_8));

        assertEquals("manual", logs.get(0).get("recordingMethod").asString());
        assertEquals("aspect", logs.get(1).get("recordingMethod").asString());
        assertEquals(
                PointsGrantSupport.grantAction(
                        ManualAuditPointService.class.getSimpleName(), actor, member, points),
                logs.get(0).get("action").asString());
        assertEquals(
                PointsGrantSupport.grantAction(
                        AspectAuditPointService.class.getSimpleName(), actor, member, points),
                logs.get(1).get("action").asString());

        Instant first = Instant.parse(logs.get(0).get("recordedAt").asString());
        Instant second = Instant.parse(logs.get(1).get("recordedAt").asString());
        assertFalse(second.isBefore(first));
    }

    @ParameterizedTest
    @CsvSource({
            "self, 0",
            "self, 1001",
            "proxy, 0",
            "proxy, 1001"
    })
    void invalidPointsViaEndpointIsBadRequest(String call, int points) throws Exception {
        int aspectBefore = aspectLogCount();
        HttpResponse<String> response = viaRequest(call, "operator", "m3", points);
        assertEquals(400, response.statusCode());
        JsonNode error = MAPPER.readTree(response.body());
        assertEquals(InvalidPointsException.MESSAGE, error.get("message").asString());

        if ("proxy".equals(call)) {
            assertEquals(aspectBefore + 1, aspectLogCount());
            JsonNode failure = findLog("aspect", "FAILURE");
            assertEquals(InvalidPointsException.class.getName(), failure.get("exceptionClass").asString());
        } else {
            assertEquals(aspectBefore, aspectLogCount());
        }

        JsonNode after = grant("manual", "probe", "m3", 7);
        assertEquals(7, after.get("memberPoints").asInt());
    }

    @Test
    void invalidStyleDoesNotAppendLogs() throws Exception {
        int before = logCount();
        HttpResponse<String> response = grantRequest("broken", "op", "m1", 10);
        assertEquals(400, response.statusCode());
        assertEquals(before, logCount());
    }

    @Test
    void invalidCallDoesNotAppendLogs() throws Exception {
        int before = logCount();
        HttpResponse<String> response = viaRequest("broken", "op", "m1", 10);
        assertEquals(400, response.statusCode());
        assertEquals(before, logCount());
    }

    @Test
    void selfInvocationDoesNotAppendAspectLogs() throws Exception {
        int before = aspectLogCount();
        HttpResponse<String> response = viaRequest("self", "operator", "m2", 50);
        assertEquals(200, response.statusCode());
        assertEquals(before, aspectLogCount());
        JsonNode body = MAPPER.readTree(response.body());
        assertEquals(50, body.get("memberPoints").asInt());
    }

    @Test
    void proxyInvocationAppendsOneAspectLog() throws Exception {
        int before = aspectLogCount();
        HttpResponse<String> response = viaRequest("proxy", "operator", "m2", 50);
        assertEquals(200, response.statusCode());
        assertEquals(before + 1, aspectLogCount());
        JsonNode log = lastAspectLog();
        assertEquals("SUCCESS", log.get("result").asString());
        assertEquals("aspect", log.get("recordingMethod").asString());
        JsonNode body = MAPPER.readTree(response.body());
        assertEquals(50, body.get("memberPoints").asInt());
    }

    @Test
    void auditLessonPageHasForms() throws Exception {
        MvcResult result = mockMvc.perform(get("/lessons/audit-log-aop"))
                .andExpect(status().isOk())
                .andReturn();
        String html = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(html.contains("data-lesson-id=\"audit-log-aop\""));
        assertTrue(html.contains("id=\"result\""));
        assertTrue(html.contains("id=\"quiz\""));
        assertTrue(html.contains("id=\"sources\""));
        assertTrue(html.contains("execute(form)"));
        assertAction(html, "記録とポイントをリセット", "POST", "/api/audit/reset", false);
        assertAction(html, "監査ログ一覧", "GET", "/api/audit/logs", false);
        assertPointsForm(html, "manual・100 ポイント付与", "manual", "100");
        assertPointsForm(html, "aspect・100 ポイント付与", "aspect", "100");
        assertViaForm(html, "via=self・自己呼び出し", "self", "50");
        assertViaForm(html, "via=proxy・別 Bean 経由", "proxy", "50");
    }

    @Test
    void auditLessonSourcesAreFourClasses() throws Exception {
        mockMvc.perform(get("/api/lessons/audit-log-aop/sources"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].className").value(ManualAuditPointService.class.getName()))
                .andExpect(jsonPath("$[1].className").value(AspectAuditPointService.class.getName()))
                .andExpect(jsonPath("$[2].className").value(AuditLoggingAspect.class.getName()))
                .andExpect(jsonPath("$[3].className").value(Audited.class.getName()));
    }

    @Test
    void auditLessonQuizHidesAnswers() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/lessons/audit-log-aop/quiz"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andReturn();
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode file = MAPPER.readTree(Path.of("src/main/resources/quizzes/audit-log-aop.json").toFile());
        JsonNode view = MAPPER.readTree(body);
        for (int i = 0; i < file.size(); i++) {
            assertEquals(file.get(i).get("id").asString(), view.get(i).get("id").asString());
            assertFalse(body.contains(file.get(i).get("explanation").asString()));
            assertFalse(view.get(i).has("answer"));
            assertFalse(view.get(i).has("explanation"));
        }
    }

    private void assertGrantAccepted(String style, String actor, String member, int points) throws Exception {
        JsonNode result = grant(style, actor, member, points);
        assertEquals(member, result.get("member").asString());
        assertEquals(points, result.get("points").asInt());
        assertEquals(points, result.get("memberPoints").asInt());
        JsonNode log = soleLog();
        assertEquals("SUCCESS", log.get("result").asString());
        assertEquals(null, logText(log, "exceptionClass"));
    }

    private JsonNode grant(String style, String actor, String member, int points) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/audit/points")
                        .param("style", style)
                        .param("actor", actor)
                        .param("member", member)
                        .param("points", String.valueOf(points)))
                .andExpect(status().isOk())
                .andReturn();
        return MAPPER.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> grantRequest(String style, String actor, String member, int points)
            throws Exception {
        String query = "style=" + style + "&actor=" + actor + "&member=" + member + "&points=" + points;
        return http.send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/audit/points?" + query))
                        .POST(HttpRequest.BodyPublishers.noBody())
                        .build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> viaRequest(String call, String actor, String member, int points)
            throws Exception {
        String query = "call=" + call + "&actor=" + actor + "&member=" + member + "&points=" + points;
        return http.send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/audit/points/via?" + query))
                        .POST(HttpRequest.BodyPublishers.noBody())
                        .build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private JsonNode soleLog() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/audit/logs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andReturn();
        return MAPPER.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)).get(0);
    }

    private int logCount() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/audit/logs")).andExpect(status().isOk()).andReturn();
        return MAPPER.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)).size();
    }

    private int aspectLogCount() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/audit/logs")).andExpect(status().isOk()).andReturn();
        JsonNode logs = MAPPER.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        int count = 0;
        for (JsonNode log : logs) {
            if ("aspect".equals(log.get("recordingMethod").asString())) {
                count++;
            }
        }
        return count;
    }

    private JsonNode findLog(String recordingMethod, String result) throws Exception {
        MvcResult response = mockMvc.perform(get("/api/audit/logs")).andExpect(status().isOk()).andReturn();
        JsonNode logs = MAPPER.readTree(response.getResponse().getContentAsString(StandardCharsets.UTF_8));
        for (JsonNode log : logs) {
            if (recordingMethod.equals(log.get("recordingMethod").asString())
                    && result.equals(log.get("result").asString())) {
                return log;
            }
        }
        throw new AssertionError("no log for " + recordingMethod + " " + result);
    }

    private JsonNode lastAspectLog() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/audit/logs")).andExpect(status().isOk()).andReturn();
        JsonNode logs = MAPPER.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        for (int i = logs.size() - 1; i >= 0; i--) {
            if ("aspect".equals(logs.get(i).get("recordingMethod").asString())) {
                return logs.get(i);
            }
        }
        throw new AssertionError("no aspect log");
    }

    private static void assertLogFieldsEqualExceptRecordingMethod(JsonNode manual, JsonNode aspect) {
        assertEquals(manual.get("actor").asString(), aspect.get("actor").asString());
        assertEquals(manual.get("action").asString(), aspect.get("action").asString().replace(
                AspectAuditPointService.class.getSimpleName(),
                ManualAuditPointService.class.getSimpleName()));
        assertEquals(manual.get("result").asString(), aspect.get("result").asString());
        assertEquals(logText(manual, "exceptionClass"), logText(aspect, "exceptionClass"));
    }

    private static String logText(JsonNode log, String field) {
        if (!log.has(field) || log.get(field).isNull()) {
            return null;
        }
        return log.get(field).asString();
    }

    private static boolean containsType(Class<?> type, Class<?> dependency) {
        for (Constructor<?> ctor : type.getDeclaredConstructors()) {
            for (Class<?> param : ctor.getParameterTypes()) {
                if (param.equals(dependency)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void assertPointsForm(String html, String button, String style, String points) {
        String form = formFor(html, button);
        assertEquals("POST", attr(form, "data-method"), button);
        assertEquals("/api/audit/points", attr(form, "data-path"), button);
        assertTrue(form.contains("name=\"style\" value=\"" + style + "\" data-query=\"true\""), button);
        assertTrue(form.contains("name=\"points\" value=\"" + points + "\" data-query=\"true\""), button);
    }

    private static void assertViaForm(String html, String button, String call, String points) {
        String form = formFor(html, button);
        assertEquals("POST", attr(form, "data-method"), button);
        assertEquals("/api/audit/points/via", attr(form, "data-path"), button);
        assertTrue(form.contains("name=\"call\" value=\"" + call + "\" data-query=\"true\""), button);
        assertTrue(form.contains("name=\"points\" value=\"" + points + "\" data-query=\"true\""), button);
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

}
