package com.jardinahora.backend.services;

import com.jardinahora.backend.models.User;
import com.jardinahora.backend.repositories.UserRepository;
import com.jardinahora.backend.repositories.UserRoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.UUID;

/** Retira acessos e contas. O sistema nunca fica sem administração, e a perda vale na hora. */
@Service
@RequiredArgsConstructor
public class AccessService {

    public enum Result { DONE, NOT_FOUND, INVALID_ROLE, LAST_ADMIN }

    /** USER é o acesso básico de quem tem conta: para tirá-lo, apaga-se a conta. */
    private static final Set<String> REMOVABLE = Set.of("DRIVER", "ADMIN");

    private final UserRepository users;
    private final UserRoleRepository roles;
    private final SessionRegistry sessions;

    @Transactional
    public Result removeRole(String username, String role) {
        if (!REMOVABLE.contains(role)) {
            return Result.INVALID_ROLE;
        }
        lockAdmins();
        User user = users.findByUsername(username);
        if (user == null) {
            return Result.NOT_FOUND;
        }
        if ("ADMIN".equals(role) && isLastAdmin(user)) {
            return Result.LAST_ADMIN;
        }
        if (user.getRoles().removeIf(found -> role.equals(found.getName()))) {
            users.save(user);
            endSessions(username);
        }
        return Result.DONE;
    }

    @Transactional
    public Result deleteUser(UUID id) {
        lockAdmins();
        User user = users.findById(id).orElse(null);
        if (user == null) {
            return Result.NOT_FOUND;
        }
        if (isLastAdmin(user)) {
            return Result.LAST_ADMIN;
        }
        users.delete(user);
        endSessions(user.getUsername());
        return Result.DONE;
    }

    /** Dois administradores não conseguem tirar um ao outro ao mesmo tempo: o segundo pedido espera o primeiro. */
    public void lockAdmins() {
        roles.lockByName("ADMIN");
    }

    public boolean isLastAdmin(User user) {
        return isAdmin(user) && users.countEnabledByRole("ADMIN") <= (user.isEnabled() ? 1 : 0);
    }

    private static boolean isAdmin(User user) {
        return user.getRoles() != null && user.getRoles().stream().anyMatch(role -> "ADMIN".equals(role.getName()));
    }

    /** O acesso fica guardado na sessão: sem encerrá-la, a pessoa continuaria com ele até sair. */
    public void endSessions(String username) {
        sessions.getAllPrincipals().stream()
                .filter(principal -> principal instanceof UserDetails details && username.equals(details.getUsername()))
                .flatMap(principal -> sessions.getAllSessions(principal, false).stream())
                .forEach(SessionInformation::expireNow);
    }
}
