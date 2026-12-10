package com.motothon.learning.controller;

import com.motothon.learning.dto.HelloResponse;
import com.motothon.learning.service.HelloService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HelloController {

    private final HelloService helloService;

    public HelloController(HelloService helloService) {
        this.helloService = helloService;
    }

    @GetMapping("/api/hello")
    public HelloResponse hello() {
        return helloService.hello();
    }
}
