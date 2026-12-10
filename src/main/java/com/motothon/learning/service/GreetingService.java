package com.motothon.learning.service;

import com.motothon.learning.dto.GreetingResponse;
import org.springframework.stereotype.Service;

@Service
public class GreetingService {

    public enum Language {
        ja,
        en
    }

    public GreetingResponse greet(String name, Language lang) {
        String message = switch (lang) {
            case ja -> "こんにちは、" + name;
            case en -> "Hello, " + name;
        };
        return new GreetingResponse(name, lang.name(), message);
    }
}
