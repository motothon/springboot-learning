package com.motothon.learning.controller;

import com.motothon.learning.dto.HelloResponse;
import com.motothon.learning.service.HelloService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class HelloControllerServiceOverrideTest {

    private final MockMvc mockMvc;

    @MockitoBean
    private HelloService helloService;

    @Autowired
    HelloControllerServiceOverrideTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    @Test
    void helloReturnsSubstitutedServiceMessage() throws Exception {
        when(helloService.hello()).thenReturn(new HelloResponse("from-hello-service"));
        mockMvc.perform(get("/api/hello"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("from-hello-service"));
    }
}
