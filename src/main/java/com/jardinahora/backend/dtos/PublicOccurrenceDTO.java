package com.jardinahora.backend.dtos;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.jardinahora.backend.models.SpecialOccurrence;
import com.jardinahora.backend.models.SpecialOccurrence.Destination;
import com.jardinahora.backend.models.SpecialOccurrence.Type;

import java.time.LocalDate;
import java.time.LocalTime;

/** O que muda nos horários, para quem não entrou. O motivo é texto livre e pode citar pessoas: fica de fora. */
public record PublicOccurrenceDTO(
        Type type,
        LocalDate startDate,
        LocalDate endDate,
        @JsonFormat(pattern = "HH:mm") LocalTime startTime,
        @JsonFormat(pattern = "HH:mm") LocalTime endTime,
        Destination destination,
        Integer numberOfTrips
) {

    public static PublicOccurrenceDTO from(SpecialOccurrence o) {
        return new PublicOccurrenceDTO(o.getType(), o.getStartDate(), o.getEndDate(), o.getStartTime(), o.getEndTime(),
                o.getDestination(), o.getNumberOfTrips());
    }
}
