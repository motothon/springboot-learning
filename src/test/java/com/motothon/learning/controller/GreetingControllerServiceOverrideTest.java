package com.motothon.learning.controller;

import com.motothon.learning.dto.GreetingResponse;
import com.motothon.learning.service.GreetingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class GreetingControllerServiceOverrideTest {

    private final MockMvc mockMvc;

    @MockitoBean
    private GreetingService greetingService;

    @Autowired
    GreetingControllerServiceOverrideTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    @Test
    void greetReturnsSubstitutedServiceResponse() throws Exception {
        when(greetingService.greet(anyString(), any())).thenReturn(
                new GreetingResponse("substituted-name", "en", "substituted-message"));
        mockMvc.perform(get("/api/greetings/{name}", "ignored").param("lang", "en"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("substituted-name"))
                .andExpect(jsonPath("$.lang").value("en"))
                .andExpect(jsonPath("$.message").value("substituted-message"));
    }
}
