package com.jardinahora.backend.models;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import org.hibernate.annotations.Where;
import org.springframework.hateoas.RepresentationModel;

import java.util.UUID;
import java.io.Serializable;
import java.util.Date;

@Entity
@Table(name = "TB_TRAVEL")
@Where(clause = "removed_at is null") // apagada: some de todas as consultas, e o registro fica
public class Travel extends RepresentationModel<Travel> implements Serializable {
     private static final long serialVersionUID = 1L;
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;
    private String driver;
    private String vehicle;
    private Date date;
    private Date startTime;
    private Date endTime;
    private Integer distanceTraveled;
    private Integer numberOfTrips;
    @Temporal(TemporalType.TIMESTAMP)
    @Column(columnDefinition = "timestamp(6) with time zone")
    private Date removedAt;

    @Version
    @Column(nullable = false)
    private Long version;

    public Long getVersion() {
        return version;
    }
    public UUID getId() {
        return id;
    }
    public void setId(UUID id) {
        this.id = id;
    }
    public String getDriver() {
        return driver;
    }
    public void setDriver(String driver) {
        this.driver = driver;
    }
    public String getVehicle() {
        return vehicle;
    }
    public void setVehicle(String vehicle) {
        this.vehicle = vehicle;
    }
    public Date getDate() {
        return date;
    }
    public void setDate(Date date) {
        this.date = date;
    }
    public Date getStartTime() {
        return startTime;
    }
    public void setStartTime(Date startTime) {
        this.startTime = startTime;
    }
    public Date getEndTime() {
        return endTime;
    }
    public void setEndTime(Date endTime) {
        this.endTime = endTime;
    }
    public Integer getDistanceTraveled() {
        return distanceTraveled;
    }
    public void setDistanceTraveled(Integer distanceTraveled) {
        this.distanceTraveled = distanceTraveled;
    }
    public Integer getNumberOfTrips() {
        return numberOfTrips;
    }
    public void setNumberOfTrips(Integer numberOfTrips) {
        this.numberOfTrips = numberOfTrips;
    }

    @JsonIgnore
    public Date getRemovedAt() {
        return removedAt;
    }
    public void setRemovedAt(Date removedAt) {
        this.removedAt = removedAt;
    }
}
