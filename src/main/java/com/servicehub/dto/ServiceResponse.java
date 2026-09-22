package com.servicehub.dto;

import com.servicehub.model.ServiceCategory;
import com.servicehub.model.ServiceOffering;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Schema(description = "Serviço oferecido por um prestador")
public record ServiceResponse(

        @Schema(description = "Identificador do serviço", example = "1")
        Long id,

        @Schema(description = "Título do serviço", example = "Instalação elétrica residencial")
        String title,

        @Schema(description = "Descrição detalhada", example = "Instalação de tomadas, interruptores e disjuntores em casas e apartamentos.")
        String description,

        @Schema(description = "Preço em reais", example = "150.00")
        BigDecimal price,

        @Schema(description = "Categoria", example = "ELECTRICAL")
        ServiceCategory category,

        @Schema(description = "Indica se o serviço está ativo no catálogo", example = "true")
        Boolean active,

        @Schema(description = "Id do prestador responsável", example = "1")
        Long providerId,

        @Schema(description = "Nome do prestador responsável", example = "Carlos Eduardo Souza")
        String providerName,

        @Schema(description = "Data de cadastro", example = "2026-09-22T19:30:00")
        LocalDateTime createdAt,

        @Schema(description = "Data da última alteração", example = "2026-09-22T19:45:00")
        LocalDateTime updatedAt
) {

    public static ServiceResponse from(ServiceOffering service) {
        return new ServiceResponse(service.getId(), service.getTitle(), service.getDescription(), service.getPrice(),
                service.getCategory(), service.getActive(), service.getProvider().getId(),
                service.getProvider().getFullName(), service.getCreatedAt(), service.getUpdatedAt());
    }
}
