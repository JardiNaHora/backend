package com.jardinahora.backend.controllers;

import com.jardinahora.backend.dtos.PublicOccurrenceDTO;
import com.jardinahora.backend.dtos.SpecialOccurrenceDTO;
import com.jardinahora.backend.models.SpecialOccurrence;
import com.jardinahora.backend.repositories.SpecialOccurrenceRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/special-occurrence")
@RequiredArgsConstructor
public class SpecialOccurrenceController {

    private static final ZoneId CAMPUS = ZoneId.of("America/Fortaleza");

    private final SpecialOccurrenceRepository occurrences;

    /** Na ordem de registro. */
    @GetMapping
    public List<SpecialOccurrence> getAll() {
        return occurrences.findByStartDateNotNullOrderByCreatedAtAscIdAsc();
    }

    /** Sem login: só o que muda nos horários de hoje em diante, na ordem de registro. */
    @GetMapping("/public")
    public List<PublicOccurrenceDTO> getPublic() {
        return occurrences.findByEndDateGreaterThanEqualOrderByCreatedAtAscIdAsc(LocalDate.now(CAMPUS)).stream()
                .map(PublicOccurrenceDTO::from).toList();
    }

    @PostMapping
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<SpecialOccurrence> create(@RequestBody @Valid SpecialOccurrenceDTO dto) {
        var occurrence = new SpecialOccurrence();
        BeanUtils.copyProperties(dto, occurrence);
        if (dto.type() == SpecialOccurrence.Type.REMOVE) {
            occurrence.setDestination(null);
            occurrence.setNumberOfTrips(null);
        }
        // Microssegundos: é o que o PostgreSQL guarda.
        Instant createdAt = dto.createdAt() == null ? Instant.now() : dto.createdAt();
        occurrence.setCreatedAt(createdAt.truncatedTo(ChronoUnit.MICROS));
        return ResponseEntity.status(HttpStatus.CREATED).body(occurrences.save(occurrence));
    }

    /** Apagar de novo a mesma ocorrência também dá certo: o resultado é o mesmo. */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        occurrences.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
