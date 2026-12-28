package com.jardinahora.backend.controllers;

import com.jardinahora.backend.services.PositionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class PositionController {

    private final PositionService positionService;

    /** Sem sinal do veículo: 204, sem corpo. */
    @GetMapping("/position")
    public ResponseEntity<PositionService.Position> current() {
        return positionService.current().map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }
}
