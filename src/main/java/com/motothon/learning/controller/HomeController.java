package com.motothon.learning.controller;

import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    @GetMapping("/")
    public String index(Model model) {
        List<String> lessons = List.of();
        model.addAttribute("lessons", lessons);
        return "index";
    }
}
