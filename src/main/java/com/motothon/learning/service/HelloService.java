package com.motothon.learning.service;

import com.motothon.learning.dto.HelloResponse;
import org.springframework.stereotype.Service;

@Service
public class HelloService {

    public HelloResponse hello() {
        return new HelloResponse("Hello, Spring Boot!");
    }
}
