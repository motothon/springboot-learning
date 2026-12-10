package com.motothon.learning.controller;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.ui.ConcurrentModel;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.server.ResponseStatusException;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class LessonPageControllerTest {

    private final MockMvc mockMvc;
    private final LessonPageController controller;

    @Autowired
    LessonPageControllerTest(MockMvc mockMvc, LessonPageController controller) {
        this.mockMvc = mockMvc;
        this.controller = controller;
    }

    @Test
    void lessonOnePageShowsExplanationAndSlots() throws Exception {
        mockMvc.perform(get("/lessons/get-and-rest-controller"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Language", "ja"))
                .andExpect(content().string(containsString("lang=\"ja\"")))
                .andExpect(content().string(containsString(
                        "HelloController が GET /api/hello を受け、HelloService が文言を作り、HelloResponse が JSON になります。")))
                .andExpect(content().string(containsString("<input")))
                .andExpect(content().string(containsString("実行")))
                .andExpect(content().string(containsString("id=\"result\"")))
                .andExpect(content().string(containsString("id=\"quiz\"")))
                .andExpect(content().string(containsString("id=\"sources\"")))
                .andExpect(content().string(containsString("value=\"/api/hello\"")));
    }

    @Test
    void lessonTwoPageShowsExplanationAndSlots() throws Exception {
        mockMvc.perform(get("/lessons/path-variable-and-request-param"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Language", "ja"))
                .andExpect(content().string(containsString("lang=\"ja\"")))
                .andExpect(content().string(containsString("lang を省略すると ja になります。")))
                .andExpect(content().string(containsString("ja と en 以外は 400 です。")))
                .andExpect(content().string(containsString("@PathVariable")))
                .andExpect(content().string(containsString("@RequestParam")))
                .andExpect(content().string(containsString("<input")))
                .andExpect(content().string(containsString("value=\"太郎\"")))
                .andExpect(content().string(containsString("data-query=\"true\"")))
                .andExpect(content().string(containsString("data-path=\"/api/greetings/{name}\"")))
                .andExpect(content().string(containsString(">実行</button>")))
                .andExpect(content().string(containsString("id=\"result\"")))
                .andExpect(content().string(containsString("id=\"quiz\"")))
                .andExpect(content().string(containsString("id=\"sources\"")));
    }

    @Test
    void unknownLessonIsNotFound() throws Exception {
        mockMvc.perform(get("/lessons/no-such-lesson"))
                .andExpect(status().isNotFound());
    }

    @Test
    void traversalLessonIdIsNotFound() throws Exception {
        mockMvc.perform(get("/lessons/{id}", "../etc/passwd"))
                .andExpect(status().isNotFound());
    }

    @Test
    void singleSegmentInvalidIdsReachThePageController() throws Exception {
        for (String id : List.of("..", "Get-Basics", "a.b")) {
            MvcResult result = mockMvc.perform(get("/lessons/{id}", id)).andReturn();
            assertEquals(404, result.getResponse().getStatus(), id);
            assertEquals(LessonPageController.class, controllerType(result), id);
        }
    }

    private static Class<?> controllerType(MvcResult result) {
        Object handler = result.getHandler();
        if (!(handler instanceof HandlerMethod method)) {
            throw new AssertionError(String.valueOf(handler));
        }
        return method.getBeanType();
    }

    @Test
    void rawTraversalIdIsNotFound() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> controller.page("../etc/passwd", new ConcurrentModel()));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }
}
