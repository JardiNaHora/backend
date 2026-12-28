package com.jardinahora.backend.models;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import org.springframework.hateoas.RepresentationModel;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "TB_VEHICLE")
public class Vehicle extends RepresentationModel<Vehicle> implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;
    private String type;
    private String name;
    private String plate;
    private Integer passengers;
    /** Vazio: em uso. Preenchido: apagado no painel, com o histórico guardado. */
    @JsonIgnore
    private Instant removedAt;

    @Version
    @Column(nullable = false)
    private Long version;

    public Long getVersion() {
        return version;
    }

    public Instant getRemovedAt() {
        return removedAt;
    }
    public void setRemovedAt(Instant removedAt) {
        this.removedAt = removedAt;
    }


    public UUID getId() {
        return id;
    }
    public void setId(UUID id) {
        this.id = id;
    }
    public String getType() {
        return type;
    }
    public void setType(String type) {
        this.type = type;
    }
    public String getName() {
        return name;
    }
    public void setName(String name) {
        this.name = name;
    }
    public String getPlate() {
        return plate;
    }
    public void setPlate(String plate) {
        this.plate = plate;
    }
    public Integer getPassengers() {
        return passengers;
    }
    public void setPassengers(Integer passengers) {
        this.passengers = passengers;
    }
    

   
}
