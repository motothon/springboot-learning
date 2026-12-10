package com.motothon.learning.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PracticeLogRequest(
        @NotBlank(message = "必須です") @Size(max = 40, message = "40文字までです") String title,
        @NotNull(message = "必須です") @Min(value = 1, message = "1以上です") @Max(value = 180, message = "180以下です") Integer minutes,
        boolean published) {

    @JsonCreator(mode = JsonCreator.Mode.PROPERTIES)
    public static PracticeLogRequest fromJson(
            @JsonProperty("title") String title,
            @JsonProperty("minutes") Integer minutes,
            @JsonProperty("published") Boolean published) {
        return new PracticeLogRequest(title, minutes, Boolean.TRUE.equals(published));
    }
}
