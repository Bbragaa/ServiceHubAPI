package com.servicehub.dto;

import com.servicehub.model.ServiceCategory;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Schema(description = "Dados para cadastrar (POST) ou substituir por completo (PUT) um serviço")
public record ServiceRequest(

        @Schema(description = "Título do serviço", example = "Instalação elétrica residencial", requiredMode = REQUIRED,
                maxLength = 150)
        @NotBlank
        @Size(max = 150)
        String title,

        @Schema(description = "Descrição detalhada do que está incluso",
                example = "Instalação de tomadas, interruptores e disjuntores em casas e apartamentos.", maxLength = 2000)
        @Size(max = 2000)
        String description,

        @Schema(description = "Preço em reais (maior que zero, até 2 casas decimais)", example = "150.00",
                requiredMode = REQUIRED, minimum = "0.01")
        @NotNull
        @DecimalMin(value = "0.01", message = "deve ser maior que zero")
        @Digits(integer = 8, fraction = 2)
        BigDecimal price,

        @Schema(description = "Categoria do serviço", example = "ELECTRICAL", requiredMode = REQUIRED)
        @NotNull
        ServiceCategory category,

        @Schema(description = "Id do usuário prestador (role PROVIDER) que oferece o serviço", example = "1",
                requiredMode = REQUIRED)
        @NotNull
        @Positive
        Long providerId
) {
}
