package com.motothon.learning.controller;

import com.motothon.learning.dto.GreetingResponse;
import com.motothon.learning.service.GreetingService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class GreetingController {

    private final GreetingService greetingService;

    public GreetingController(GreetingService greetingService) {
        this.greetingService = greetingService;
    }

    @GetMapping("/api/greetings/{name}")
    public GreetingResponse greet(@PathVariable String name, @RequestParam(required = false) String lang) {
        String resolved = lang == null ? "ja" : lang;
        GreetingService.Language language = switch (resolved) {
            case "ja" -> GreetingService.Language.ja;
            case "en" -> GreetingService.Language.en;
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "lang は ja か en です");
        };
        return greetingService.greet(name, language);
    }
}
