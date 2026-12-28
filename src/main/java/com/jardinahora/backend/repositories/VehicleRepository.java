package com.jardinahora.backend.repositories;

import com.jardinahora.backend.models.Vehicle;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Veículo apagado no painel fica guardado, com removedAt preenchido. */
public interface VehicleRepository extends JpaRepository<Vehicle, UUID> {

    Page<Vehicle> findByRemovedAtIsNull(Pageable pageable);

    List<Vehicle> findByRemovedAtIsNull();

    Optional<Vehicle> findByIdAndRemovedAtIsNull(UUID id);
}
