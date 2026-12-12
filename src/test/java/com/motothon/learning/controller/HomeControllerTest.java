package com.motothon.learning.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class HomeControllerTest {

    private final MockMvc mockMvc;

    @Autowired
    HomeControllerTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    @Test
    void homeListsLessonsInOrder() throws Exception {
        String html = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Language", "ja"))
                .andExpect(content().string(containsString("lang=\"ja\"")))
                .andExpect(content().string(containsString("id=\"lesson-list\"")))
                .andExpect(content().string(not(containsString("レッスンはまだありません"))))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String list = lessonList(html);
        String[] items = list.split("<li");
        assertEquals(8, items.length - 1);
        assertTrue(items[1].contains("href=\"/lessons/get-and-rest-controller\""));
        assertTrue(items[1].contains("GET と @RestController"));
        assertTrue(items[2].contains("href=\"/lessons/path-variable-and-request-param\""));
        assertTrue(items[2].contains("@PathVariable と @RequestParam"));
        assertTrue(items[3].contains("href=\"/lessons/post-and-valid\""));
        assertTrue(items[3].contains("POST と @Valid"));
        assertTrue(items[4].contains("href=\"/lessons/problem-detail\""));
        assertTrue(items[4].contains("@RestControllerAdvice と ProblemDetail"));
        assertTrue(items[5].contains("href=\"/lessons/layers-and-di\""));
        assertTrue(items[5].contains("レイヤー構成と DI"));
        assertTrue(items[6].contains("href=\"/lessons/dto-and-entity\""));
        assertTrue(items[6].contains("DTO とエンティティ"));
        assertTrue(items[7].contains("href=\"/lessons/transactional\""));
        assertTrue(items[7].contains("@Transactional（トランザクション）"));
        assertTrue(items[8].contains("href=\"/lessons/audit-log-aop\""));
        assertTrue(items[8].contains("監査ログと AOP"));
    }

    private static String lessonList(String html) {
        int start = html.indexOf("id=\"lesson-list\"");
        int end = html.indexOf("</ul>", start);
        return html.substring(start, end);
    }
}
