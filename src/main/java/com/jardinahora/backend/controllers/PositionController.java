package com.jardinahora.backend.controllers;

import com.jardinahora.backend.services.PositionService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class PositionController {

    private final PositionService positionService;

    @GetMapping("/position")
    public PositionService.Position current() {
        return positionService.current();
    }
}
