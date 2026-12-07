package com.servicehub.controller;

import com.servicehub.dto.InfoResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/info")
@Tag(name = "Informações", description = "Status e versão da API")
public class InfoController {

    private final String version;

    public InfoController(@Value("${app.version}") String version) {
        this.version = version;
    }

    @GetMapping
    @SecurityRequirements
    @Operation(summary = "Verificar se a API está no ar",
            description = "Rota pública usada pela bancada de testes e pelo healthcheck do Docker.")
    @ApiResponse(responseCode = "200", description = "API no ar")
    public ResponseEntity<InfoResponse> info() {
        return ResponseEntity.ok(new InfoResponse("OK", version, "ServiceHub API no ar"));
    }
}
