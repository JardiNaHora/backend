package com.jardinahora.backend.dtos;

import com.jardinahora.backend.utils.DateTimeConverter;
import com.jardinahora.backend.validators.ValidDateTimeFormat;
import com.jardinahora.backend.validators.ValidOperatingHours;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/**
 * DTO para criação e atualização de registros de viagem
 * 
 * RN08: Quantidade de viagens deve ser um número inteiro maior ou igual a zero
 * RN10: Data e hora devem estar no formato DD/MM/AAAA HH:MM
 * RN01: A Jardineira funciona de segunda a sexta-feira, das 7h às 22h
 */
public record TravelDTO(
        @NotBlank(message = "Nome do motorista é obrigatório")
        @Size(max = 255, message = "Nome do motorista deve ter até 255 letras")
        String driver,
        
        @NotBlank(message = "Identificação do veículo é obrigatória")
        @Size(max = 255, message = "Identificação do veículo deve ter até 255 letras")
        String vehicle,
        
        @NotBlank(message = "Data é obrigatória")
        @ValidDateTimeFormat(message = "Data deve estar no formato DD/MM/AAAA")
        String date,
        
        @NotBlank(message = "Horário de início é obrigatório")
        @ValidDateTimeFormat(message = "Horário de início deve estar no formato DD/MM/AAAA HH:MM")
        @ValidOperatingHours(message = "Horário de início deve estar dentro do horário de funcionamento (Seg-Sex, 7h-22h)")
        String startTime,
        
        @NotBlank(message = "Horário de término é obrigatório")
        @ValidDateTimeFormat(message = "Horário de término deve estar no formato DD/MM/AAAA HH:MM")
        @ValidOperatingHours(message = "Horário de término deve estar dentro do horário de funcionamento (Seg-Sex, 7h-22h)")
        String endTime,
        
        @NotNull(message = "Distância percorrida é obrigatória")
        @Min(value = 0, message = "Distância percorrida não pode ser negativa")
        Integer distanceTraveled,
        
        @NotNull(message = "Número de viagens é obrigatório")
        @Min(value = 0, message = "Número de viagens deve ser maior ou igual a zero")
        Integer numberOfTrips,

        /** Na correção, a versão que a pessoa abriu. Sem ela, não há como saber se alguém mudou antes. */
        Long version
) {
    @AssertTrue(message = "O término deve ser depois do início, no mesmo dia da viagem")
    public boolean isIntervalValid() {
        LocalDateTime day = DateTimeConverter.parse(date);
        LocalDateTime start = DateTimeConverter.parse(startTime);
        LocalDateTime end = DateTimeConverter.parse(endTime);
        // Data ilegível já tem o próprio aviso.
        return day == null || start == null || end == null
                || (end.isAfter(start) && start.toLocalDate().equals(day.toLocalDate()) && end.toLocalDate().equals(day.toLocalDate()));
    }
}
