package com.motothon.learning.controller;

import com.motothon.learning.lesson.ClasspathSourceReader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class LessonSourceTraversalTest {

    private final MockMvc mockMvc;
    private final LessonSourceController controller;

    @MockitoBean
    private ClasspathSourceReader sourceReader;

    @Autowired
    LessonSourceTraversalTest(MockMvc mockMvc, LessonSourceController controller) {
        this.mockMvc = mockMvc;
        this.controller = controller;
    }

    @BeforeEach
    void rejectSourceReads() {
        lenient().when(sourceReader.read(any())).thenThrow(new AssertionError("read must not be called"));
    }

    @Test
    void unknownLessonDoesNotRead() throws Exception {
        mockMvc.perform(get("/api/lessons/no-such-lesson/sources"))
                .andExpect(status().isNotFound());
    }

    @Test
    void traversalIdDoesNotRead() throws Exception {
        mockMvc.perform(get("/api/lessons/{id}/sources", "../etc/passwd"))
                .andExpect(status().isNotFound());
    }

    @Test
    void rawTraversalIdDoesNotRead() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> controller.sources("../etc/passwd"));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }
}
