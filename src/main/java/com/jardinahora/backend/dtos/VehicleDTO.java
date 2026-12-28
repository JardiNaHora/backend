package com.jardinahora.backend.dtos;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * DTO para criação e atualização de veículos
 * 
 * RN02: Capacidade de transporte deve ser entre 30 e 40 pessoas
 */
public record VehicleDTO(
        @NotBlank(message = "Tipo do veículo é obrigatório")
        @Size(max = 255, message = "Use até 255 letras")
        String type,
        
        @NotBlank(message = "Nome do veículo é obrigatório")
        @Size(max = 255, message = "Use até 255 letras")
        String name,
        
        @NotBlank(message = "Placa do veículo é obrigatória")
        @Size(max = 255, message = "Use até 255 letras")
        String plate,
        
        @NotNull(message = "Capacidade de passageiros é obrigatória")
        @Min(value = 30, message = "A capacidade mínima é de 30 passageiros")
        @Max(value = 40, message = "A capacidade máxima é de 40 passageiros")
        Integer passengers,

        /** Na correção, a versão que a pessoa abriu. Sem ela, não há como saber se alguém mudou antes. */
        Long version
) {
}
