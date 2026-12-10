package com.motothon.learning.dto;

import java.util.List;

public record QuizSubmission(List<QuizAnswer> answers) {

    public record QuizAnswer(String id, Integer choice) {
    }
}
