package com.motothon.learning.dto;

import java.util.List;

public record QuizQuestionView(String id, String prompt, List<String> choices) {

    public QuizQuestionView {
        choices = List.copyOf(choices);
    }
}
