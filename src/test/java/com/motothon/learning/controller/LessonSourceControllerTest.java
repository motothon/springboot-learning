package com.motothon.learning.controller;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import com.motothon.learning.dto.GreetingResponse;
import com.motothon.learning.dto.HelloResponse;
import com.motothon.learning.service.GreetingService;
import com.motothon.learning.service.HelloService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class LessonSourceControllerTest {

    private final MockMvc mockMvc;

    @Autowired
    LessonSourceControllerTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    @Test
    void lessonOneSourcesMatchFilesOnDisk() throws Exception {
        mockMvc.perform(get("/api/lessons/get-and-rest-controller/sources"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].className").value("com.motothon.learning.controller.HelloController"))
                .andExpect(jsonPath("$[0].source").value(source("src/main/java/com/motothon/learning/controller/HelloController.java")))
                .andExpect(jsonPath("$[1].className").value(HelloService.class.getName()))
                .andExpect(jsonPath("$[1].source").value(source("src/main/java/com/motothon/learning/service/HelloService.java")))
                .andExpect(jsonPath("$[2].className").value(HelloResponse.class.getName()))
                .andExpect(jsonPath("$[2].source").value(source("src/main/java/com/motothon/learning/dto/HelloResponse.java")))
                .andExpect(content().string(not(containsString("class GreetingController"))));
    }

    @Test
    void lessonTwoSourcesMatchFilesOnDisk() throws Exception {
        mockMvc.perform(get("/api/lessons/path-variable-and-request-param/sources"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].className").value(GreetingController.class.getName()))
                .andExpect(jsonPath("$[0].source").value(source("src/main/java/com/motothon/learning/controller/GreetingController.java")))
                .andExpect(jsonPath("$[1].className").value(GreetingService.class.getName()))
                .andExpect(jsonPath("$[1].source").value(source("src/main/java/com/motothon/learning/service/GreetingService.java")))
                .andExpect(jsonPath("$[2].className").value(GreetingResponse.class.getName()))
                .andExpect(jsonPath("$[2].source").value(source("src/main/java/com/motothon/learning/dto/GreetingResponse.java")))
                .andExpect(content().string(not(containsString("class HelloController"))));
    }

    private static String source(String relative) throws Exception {
        return Files.readString(Path.of(relative), StandardCharsets.UTF_8).replace("\r\n", "\n");
    }
}
