package com.servicehub.dto;

import com.servicehub.model.ServiceCategory;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

@Schema(description = "Atualização parcial (PATCH) de serviço. Todos os campos são opcionais; apenas os enviados são alterados")
public record ServicePatchRequest(

        @Schema(description = "Novo título", example = "Instalação elétrica completa", maxLength = 150)
        @Size(max = 150)
        @Pattern(regexp = ".*\\S.*", message = "não deve estar em branco")
        String title,

        @Schema(description = "Nova descrição", example = "Inclui troca do quadro de distribuição.", maxLength = 2000)
        @Size(max = 2000)
        String description,

        @Schema(description = "Novo preço em reais (maior que zero)", example = "180.00", minimum = "0.01")
        @DecimalMin(value = "0.01", message = "deve ser maior que zero")
        @Digits(integer = 8, fraction = 2)
        BigDecimal price,

        @Schema(description = "Nova categoria", example = "ELECTRICAL")
        ServiceCategory category,

        @Schema(description = "Ativa (true) ou desativa (false) o serviço no catálogo", example = "false")
        Boolean active
) {
}
