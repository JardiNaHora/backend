package com.jardinahora.backend.repositories;

import com.jardinahora.backend.models.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmail(String emailId);

    User findByUsername(String username);

    List<User> findAllByUsername(String username);

    Optional<User> findByUsernameAndProviderId(String username, String providerId);
    
    /**
     * Busca usuário por token de confirmação
     */
    Optional<User> findByConfirmationToken(String confirmationToken);

    @Query("SELECT COUNT(DISTINCT u) FROM User u JOIN u.roles r WHERE r.name = :role AND u.isEnabled = true")
    long countEnabledByRole(@Param("role") String role);

}
