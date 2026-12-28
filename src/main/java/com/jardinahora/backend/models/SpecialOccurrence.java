package com.jardinahora.backend.models;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

/**
 * Mudança nos horários de alguns dias, como feriado, manutenção ou evento.
 * Datas e horas são as do campus, sem fuso.
 */
@Entity
@Table(name = "TB_SPECIAL_OCCURRENCE")
@Getter
@Setter
public class SpecialOccurrence {

    /** REMOVE cancela as viagens do intervalo; ADD acrescenta viagens. */
    public enum Type { REMOVE, ADD }

    public enum Destination { CAMPUS, METRO }

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;
    @Enumerated(EnumType.STRING)
    private Type type;
    private LocalDate startDate;
    private LocalDate endDate;
    @JsonFormat(pattern = "HH:mm")
    private LocalTime startTime;
    @JsonFormat(pattern = "HH:mm")
    private LocalTime endTime;
    /** Só para ADD. */
    @Enumerated(EnumType.STRING)
    private Destination destination;
    /** Só para ADD. */
    private Integer numberOfTrips;
    private String reason;
    /** A ordem de registro muda o resultado quando duas ocorrências se cruzam. */
    private Instant createdAt;
}
