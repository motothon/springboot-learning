package com.motothon.learning.controller;

import com.motothon.fixtures.EmptyLessonConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = EmptyLessonConfiguration.class)
@AutoConfigureMockMvc
class EmptyLessonHomeTest {

    private final MockMvc mockMvc;

    @Autowired
    EmptyLessonHomeTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    @Test
    void homeWithNoLessonsShowsEmptySentence() throws Exception {
        String html = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Language", "ja"))
                .andExpect(content().string(containsString("レッスンはまだありません")))
                .andExpect(content().string(containsString("id=\"lesson-list\"")))
                .andReturn()
                .getResponse()
                .getContentAsString();
        int start = html.indexOf("id=\"lesson-list\"");
        int end = html.indexOf("</ul>", start);
        String list = html.substring(start, end);
        assertEquals(0, count(list, "<li"));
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
