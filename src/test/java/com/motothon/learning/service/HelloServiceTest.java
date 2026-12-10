package com.motothon.learning.service;

import com.motothon.learning.dto.HelloResponse;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HelloServiceTest {

    @Test
    void helloReturnsGreeting() {
        HelloResponse response = new HelloService().hello();
        assertEquals("Hello, Spring Boot!", response.message());
    }
}
