package com.motothon.learning.controller;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.motothon.learning.entity.Account;
import com.motothon.learning.exception.TransferCheckedFailureException;
import com.motothon.learning.exception.TransferFailureException;
import com.motothon.learning.service.TransferService;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
class TransferControllerTest {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;
    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @Autowired
    TransferControllerTest(MockMvc mockMvc, JdbcTemplate jdbc) {
        this.mockMvc = mockMvc;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void resetAccounts() throws Exception {
        mockMvc.perform(post("/api/transfers/reset")).andExpect(status().isOk());
    }

    @ParameterizedTest
    @ValueSource(strings = {"transactional", "none", "checked"})
    void failureAfterPartialDebitLeavesExpectedBalances(String mode) throws Exception {
        JsonNode result = transfer(mode, 300, true);
        assertTrue(result.get("failed").asBoolean());
        assertNotNull(result.get("failureExceptionClass").asString());
        assertNotNull(result.get("failureExceptionMessage").asString());
        if ("transactional".equals(mode)) {
            assertBalance(result.get("after"), "A", 1000);
            assertBalance(result.get("after"), "B", 0);
            assertEquals(1000, result.get("after").get("total").asLong());
            assertEquals(TransferFailureException.class.getName(), result.get("failureExceptionClass").asString());
            assertEquals("送金を途中で失敗させました", result.get("failureExceptionMessage").asString());
        } else if ("none".equals(mode)) {
            assertBalance(result.get("after"), "A", 700);
            assertBalance(result.get("after"), "B", 0);
            assertEquals(700, result.get("after").get("total").asLong());
            assertEquals(TransferFailureException.class.getName(), result.get("failureExceptionClass").asString());
            assertEquals("送金を途中で失敗させました", result.get("failureExceptionMessage").asString());
        } else {
            assertBalance(result.get("after"), "A", 700);
            assertBalance(result.get("after"), "B", 0);
            assertEquals(700, result.get("after").get("total").asLong());
            assertEquals(TransferCheckedFailureException.class.getName(), result.get("failureExceptionClass").asString());
            assertEquals("送金を途中で失敗させました（チェック例外）", result.get("failureExceptionMessage").asString());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"transactional", "none", "checked"})
    void successMovesFundsForEveryMode(String mode) throws Exception {
        JsonNode result = transfer(mode, 300, false);
        assertFalse(result.get("failed").asBoolean());
        assertBalance(result.get("after"), "A", 700);
        assertBalance(result.get("after"), "B", 300);
        assertEquals(1000, result.get("after").get("total").asLong());
    }

    @ParameterizedTest
    @CsvSource({
            "transactional, true",
            "checked, true",
            "none, false"
    })
    void transferReportsTransactionActiveDuringTransfer(String mode, boolean expectedActive) throws Exception {
        JsonNode success = transfer(mode, 100, false);
        assertEquals(expectedActive, success.get("transactionActiveDuringTransfer").asBoolean(), "success " + mode);
        mockMvc.perform(post("/api/transfers/reset")).andExpect(status().isOk());
        JsonNode failure = transfer(mode, 100, true);
        assertTrue(failure.get("failed").asBoolean(), mode);
        assertEquals(expectedActive, failure.get("transactionActiveDuringTransfer").asBoolean(), "failure " + mode);
    }

    @ParameterizedTest
    @CsvSource({
            "transactional, 1001",
            "none, 1001",
            "checked, 1001",
            "transactional, 0",
            "none, 0",
            "checked, 0",
            "transactional, -1",
            "none, -1",
            "checked, -1"
    })
    void invalidAmountIsRejectedForEveryMode(String mode, long amount) throws Exception {
        assertTransferRejected(mode, amount, 1000, 0);
    }

    @Test
    void amountBoundariesAgainstBalance1000() throws Exception {
        assertTransferAccepted("transactional", 1000, 0, 1000);
        assertTransferAccepted("transactional", 1, 999, 1);
        assertTransferAccepted("checked", 1000, 0, 1000);
        assertTransferAccepted("none", 1000, 0, 1000);
    }

    @Test
    void invalidAmountWithFailureLeavesBalancesUnchanged() throws Exception {
        assertTransferRejected("transactional", 1001, 1000, 0);
        mockMvc.perform(post("/api/transfers/reset")).andExpect(status().isOk());
        HttpResponse<String> response = http.send(transferRequest("checked", 1001, true), text());
        assertEquals(400, response.statusCode());
        assertBalances(1000, 0);
    }

    @Test
    void resetTwiceRestoresInitialBalances() throws Exception {
        transfer("none", 200, false);
        mockMvc.perform(post("/api/transfers/reset")).andExpect(status().isOk());
        mockMvc.perform(post("/api/transfers/reset")).andExpect(status().isOk());
        assertBalances(1000, 0);
    }

    @Test
    void missingAccountsSurfaceAsServerError() throws Exception {
        jdbc.execute("delete from accounts");
        HttpResponse<String> response = http.send(transferRequest("transactional", 100, false), text());
        assertEquals(500, response.statusCode());
    }

    @Test
    void unknownModeIsBadRequest() throws Exception {
        HttpResponse<String> response = http.send(transferRequest("broken", 100, false), text());
        assertEquals(400, response.statusCode());
        JsonNode body = MAPPER.readTree(response.body());
        assertEquals(400, body.get("status").asInt());
        assertEquals("mode は transactional、none、checked のいずれかです", body.get("message").asString());
        assertBalances(1000, 0);
    }

    @Test
    void accountsListIsAscendingWithTotal() throws Exception {
        mockMvc.perform(get("/api/transfers/accounts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accounts", hasSize(2)))
                .andExpect(jsonPath("$.accounts[0].name").value("A"))
                .andExpect(jsonPath("$.accounts[0].balance").value(1000))
                .andExpect(jsonPath("$.accounts[1].name").value("B"))
                .andExpect(jsonPath("$.accounts[1].balance").value(0))
                .andExpect(jsonPath("$.total").value(1000));
    }

    @Test
    void transactionalLessonPageHasTransferForms() throws Exception {
        MvcResult result = mockMvc.perform(get("/lessons/transactional"))
                .andExpect(status().isOk())
                .andReturn();
        String html = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(html.contains("data-lesson-id=\"transactional\""));
        assertTrue(html.contains("id=\"result\""));
        assertTrue(html.contains("id=\"quiz\""));
        assertTrue(html.contains("id=\"sources\""));
        assertTrue(html.contains("execute(form)"));
        assertAction(html, "口座をリセット（A=1000、B=0）", "POST", "/api/transfers/reset", false);
        assertTransferForm(html, "transactional・300 円・成功", "transactional", "300", "false");
        assertTransferForm(html, "transactional・300 円・失敗あり", "transactional", "300", "true");
        assertTransferForm(html, "none・300 円・成功", "none", "300", "false");
        assertTransferForm(html, "none・300 円・失敗あり", "none", "300", "true");
        assertTransferForm(html, "checked・300 円・成功", "checked", "300", "false");
        assertTransferForm(html, "checked・300 円・失敗あり", "checked", "300", "true");
    }

    @Test
    void transactionalLessonSourcesAreThreeClasses() throws Exception {
        mockMvc.perform(get("/api/lessons/transactional/sources"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].className").value(TransferService.class.getName()))
                .andExpect(jsonPath("$[0].source").value(source("src/main/java/com/motothon/learning/service/TransferService.java")))
                .andExpect(jsonPath("$[1].className").value(TransferController.class.getName()))
                .andExpect(jsonPath("$[1].source").value(source("src/main/java/com/motothon/learning/controller/TransferController.java")))
                .andExpect(jsonPath("$[2].className").value(Account.class.getName()))
                .andExpect(jsonPath("$[2].source").value(source("src/main/java/com/motothon/learning/entity/Account.java")));
    }

    @Test
    void transactionalLessonQuizHidesAnswers() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/lessons/transactional/quiz"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andReturn();
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode file = MAPPER.readTree(Path.of("src/main/resources/quizzes/transactional.json").toFile());
        JsonNode view = MAPPER.readTree(body);
        assertEquals(4, file.size());
        for (int i = 0; i < file.size(); i++) {
            assertEquals(file.get(i).get("id").asString(), view.get(i).get("id").asString());
            assertFalse(body.contains(file.get(i).get("explanation").asString()));
            assertFalse(view.get(i).has("answer"));
            assertFalse(view.get(i).has("explanation"));
        }
    }

    private JsonNode transfer(String mode, long amount, boolean fail) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/transfers")
                        .param("mode", mode)
                        .param("amount", String.valueOf(amount))
                        .param("fail", String.valueOf(fail)))
                .andExpect(status().isOk())
                .andReturn();
        return MAPPER.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private void assertTransferRejected(String mode, long amount, long balanceA, long balanceB) throws Exception {
        HttpResponse<String> response = http.send(transferRequest(mode, amount, false), text());
        assertEquals(400, response.statusCode(), mode + " amount=" + amount + " -> " + response.body());
        JsonNode body = MAPPER.readTree(response.body());
        assertEquals("金額は 1 以上かつ送金元の残高以下にしてください", body.get("message").asString());
        assertBalances(balanceA, balanceB);
    }

    private void assertTransferAccepted(String mode, long amount, long balanceA, long balanceB) throws Exception {
        mockMvc.perform(post("/api/transfers/reset")).andExpect(status().isOk());
        JsonNode result = transfer(mode, amount, false);
        assertFalse(result.get("failed").asBoolean());
        assertBalance(result.get("after"), "A", balanceA);
        assertBalance(result.get("after"), "B", balanceB);
        assertEquals(balanceA + balanceB, result.get("after").get("total").asLong());
    }

    private void assertBalances(long balanceA, long balanceB) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/transfers/accounts"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode body = MAPPER.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertBalance(body, "A", balanceA);
        assertBalance(body, "B", balanceB);
        assertEquals(balanceA + balanceB, body.get("total").asLong());
    }

    private static void assertBalance(JsonNode snapshot, String name, long expected) {
        JsonNode accounts = snapshot.get("accounts");
        for (JsonNode account : accounts) {
            if (name.equals(account.get("name").asString())) {
                assertEquals(expected, account.get("balance").asLong(), name);
                return;
            }
        }
        throw new AssertionError("account " + name + " not found in " + snapshot);
    }

    private static void assertTransferForm(String html, String button, String mode, String amount, String fail) {
        String form = formFor(html, button);
        assertEquals("POST", attr(form, "data-method"), button);
        assertEquals("/api/transfers", attr(form, "data-path"), button);
        assertTrue(form.contains("name=\"mode\" value=\"" + mode + "\" data-query=\"true\""), button);
        assertTrue(form.contains("name=\"amount\" value=\"" + amount + "\" data-query=\"true\""), button);
        assertTrue(form.contains("name=\"fail\" value=\"" + fail + "\" data-query=\"true\""), button);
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

    private static String source(String relative) throws Exception {
        return Files.readString(Path.of(relative), StandardCharsets.UTF_8).replace("\r\n", "\n");
    }

    private HttpRequest transferRequest(String mode, long amount, boolean fail) {
        String query = "mode=" + mode + "&amount=" + amount + "&fail=" + fail;
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/transfers?" + query))
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();
    }

    private static HttpResponse.BodyHandler<String> text() {
        return HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8);
    }
}
