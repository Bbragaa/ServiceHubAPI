package com.servicehub.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Schema(description = "Avaliação de uma ordem concluída")
public record ReviewRequest(

        @Schema(description = "Nota de 1 a 5", example = "5", requiredMode = REQUIRED, minimum = "1", maximum = "5")
        @NotNull
        @Min(1)
        @Max(5)
        Integer rating,

        @Schema(description = "Comentário opcional", example = "Pontual e caprichosa.", maxLength = 1000)
        @Size(max = 1000)
        String comment
) {
}
