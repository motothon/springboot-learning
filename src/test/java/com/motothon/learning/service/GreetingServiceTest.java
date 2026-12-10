package com.motothon.learning.service;

import com.motothon.learning.dto.GreetingResponse;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GreetingServiceTest {

    @Test
    void japaneseMessageUsesTheName() {
        GreetingResponse response = new GreetingService().greet("太郎", GreetingService.Language.ja);
        assertEquals("太郎", response.name());
        assertEquals("ja", response.lang());
        assertEquals("こんにちは、太郎", response.message());
    }

    @Test
    void englishMessageUsesTheName() {
        GreetingResponse response = new GreetingService().greet("Ada", GreetingService.Language.en);
        assertEquals("Ada", response.name());
        assertEquals("en", response.lang());
        assertEquals("Hello, Ada", response.message());
    }
}
