package com.motothon.learning.controller;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
class GreetingControllerTest {

    private final MockMvc mockMvc;
    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @Autowired
    GreetingControllerTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    @Test
    void japaneseLangGreetsInJapanese() throws Exception {
        mockMvc.perform(get("/api/greetings/{name}", "Ada").param("lang", "ja"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Ada"))
                .andExpect(jsonPath("$.lang").value("ja"))
                .andExpect(jsonPath("$.message").value("こんにちは、Ada"));
    }

    @Test
    void englishLangGreetsInEnglish() throws Exception {
        mockMvc.perform(get("/api/greetings/{name}", "Ada").param("lang", "en"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Ada"))
                .andExpect(jsonPath("$.lang").value("en"))
                .andExpect(jsonPath("$.message").value("Hello, Ada"));
    }

    @Test
    void omittedLangDefaultsToJapanese() throws Exception {
        mockMvc.perform(get("/api/greetings/{name}", "Ada"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Ada"))
                .andExpect(jsonPath("$.lang").value("ja"))
                .andExpect(jsonPath("$.message").value("こんにちは、Ada"));
    }

    @Test
    void frenchLangIsBadRequest() throws Exception {
        HttpResponse<String> response = http.send(request("/api/greetings/Ada?lang=fr"), body());
        assertEquals(400, response.statusCode());
        assertTrue(response.body().contains("lang は ja か en です"));
    }

    @Test
    void emptyLangIsBadRequest() throws Exception {
        HttpResponse<String> response = http.send(request("/api/greetings/Ada?lang="), body());
        assertEquals(400, response.statusCode());
        assertTrue(response.body().contains("lang は ja か en です"));
    }

    @Test
    void japaneseNameIsUtf8() throws Exception {
        mockMvc.perform(get("/api/greetings/{name}", "太郎").param("lang", "ja"))
                .andExpect(status().isOk())
                .andExpect(content().encoding("UTF-8"))
                .andExpect(jsonPath("$.name").value("太郎"))
                .andExpect(jsonPath("$.lang").value("ja"))
                .andExpect(jsonPath("$.message").value("こんにちは、太郎"));
    }

    private HttpRequest request(String path) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).build();
    }

    private static HttpResponse.BodyHandler<String> body() {
        return HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8);
    }
}
