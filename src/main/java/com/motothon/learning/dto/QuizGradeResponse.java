package com.motothon.learning.dto;

import java.util.List;

public record QuizGradeResponse(int correctCount, int questionCount, List<QuizGradeItem> results) {

    public QuizGradeResponse {
        results = List.copyOf(results);
    }

    public record QuizGradeItem(String id, boolean correct, String explanation) {
    }
}
