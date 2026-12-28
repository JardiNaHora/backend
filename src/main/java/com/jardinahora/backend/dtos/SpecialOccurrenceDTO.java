package com.jardinahora.backend.dtos;

import com.jardinahora.backend.models.SpecialOccurrence.Destination;
import com.jardinahora.backend.models.SpecialOccurrence.Type;
import jakarta.validation.constraints.*;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * DTO para registrar uma ocorrência.
 *
 * @param createdAt opcional: o painel reenvia o valor ao desfazer uma exclusão, para a ocorrência voltar à mesma ordem
 */
public record SpecialOccurrenceDTO(
        @NotNull(message = "Tipo é obrigatório")
        Type type,

        @NotNull(message = "Primeiro dia é obrigatório")
        LocalDate startDate,

        @NotNull(message = "Último dia é obrigatório")
        LocalDate endDate,

        @NotNull(message = "Início é obrigatório")
        LocalTime startTime,

        @NotNull(message = "Fim é obrigatório")
        LocalTime endTime,

        Destination destination,

        @Min(value = 1, message = "O mínimo é 1 viagem")
        @Max(value = 99, message = "O máximo é 99 viagens")
        Integer numberOfTrips,

        @NotBlank(message = "Motivo é obrigatório")
        @Size(max = 255, message = "O motivo pode ter até 255 letras")
        String reason,

        Instant createdAt
) {

    @AssertTrue(message = "O período precisa ter um dia de segunda a sexta")
    public boolean isPeriodValid() {
        return startDate == null || endDate == null
                || startDate.datesUntil(endDate.isBefore(startDate) ? startDate : endDate.plusDays(1))
                        .anyMatch(day -> day.getDayOfWeek().compareTo(DayOfWeek.SATURDAY) < 0);
    }

    @AssertTrue(message = "O fim precisa ser depois do início")
    public boolean isIntervalValid() {
        return startTime == null || endTime == null || endTime.isAfter(startTime);
    }

    @AssertTrue(message = "Para acrescentar viagens, informe o sentido e o número de viagens")
    public boolean isAdditionComplete() {
        return type != Type.ADD || (destination != null && numberOfTrips != null);
    }
}
