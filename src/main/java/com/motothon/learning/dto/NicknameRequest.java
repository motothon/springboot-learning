package com.motothon.learning.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record NicknameRequest(
        @NotBlank(message = "必須です") @Size(max = 20, message = "20文字までです") String name,
        @Min(value = 1, message = "1以上です") @Max(value = 5, message = "5以下です") int rank) {
}
