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
    void homeListsLessonOne() throws Exception {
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
        assertEquals(1, count(list, "<li"));
        assertTrue(list.contains("href=\"/lessons/get-and-rest-controller\""));
        assertTrue(list.contains("GET と @RestController"));
    }

    private static String lessonList(String html) {
        int start = html.indexOf("id=\"lesson-list\"");
        int end = html.indexOf("</ul>", start);
        return html.substring(start, end);
    }

    private static int count(String html, String token) {
        int count = 0;
        int from = 0;
        while (true) {
            int found = html.indexOf(token, from);
            if (found < 0) {
                return count;
            }
            count++;
            from = found + token.length();
        }
    }
}
