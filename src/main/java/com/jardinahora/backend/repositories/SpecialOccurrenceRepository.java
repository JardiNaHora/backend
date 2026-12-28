package com.jardinahora.backend.repositories;

import com.jardinahora.backend.models.SpecialOccurrence;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface SpecialOccurrenceRepository extends JpaRepository<SpecialOccurrence, UUID> {

    /** Linhas antigas, sem período, ficam de fora. */
    List<SpecialOccurrence> findByStartDateNotNullOrderByCreatedAtAscIdAsc();

    /** As que ainda valem no dia ou depois dele. Linhas antigas, sem período, ficam de fora. */
    List<SpecialOccurrence> findByEndDateGreaterThanEqualOrderByCreatedAtAscIdAsc(LocalDate day);
}
