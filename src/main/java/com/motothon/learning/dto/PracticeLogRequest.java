package com.motothon.learning.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PracticeLogRequest(
        @NotBlank(message = "必須です") @Size(max = 40, message = "40文字までです") String title,
        @NotNull(message = "必須です") @Min(value = 1, message = "1以上です") @Max(value = 180, message = "180以下です") Integer minutes,
        @NotNull(message = "必須です") Boolean published) {
}
