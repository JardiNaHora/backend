package com.jardinahora.backend.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limite de senhas erradas: depois de 5 seguidas para o mesmo e-mail, do mesmo endereço, espera 15 minutos.
 * O endereço entra na conta para ninguém conseguir trancar a conta de outra pessoa de longe.
 * Fica na memória: reiniciar a API zera a contagem.
 */
@Component
public class LoginAttempts {

    static final int LIMIT = 5;
    static final Duration WAIT = Duration.ofMinutes(15);
    private static final int MANY = 10_000;

    private record Failures(int count, Instant last) {
    }

    private final Map<String, Failures> failures = new ConcurrentHashMap<>();
    private final Clock clock;

    @Autowired
    public LoginAttempts() {
        this(Clock.systemUTC());
    }

    LoginAttempts(Clock clock) {
        this.clock = clock;
    }

    public boolean blocked(String username, String address) {
        Failures found = failures.get(key(username, address));
        return found != null && found.count() >= LIMIT && !expired(found);
    }

    public void failed(String username, String address) {
        if (failures.size() >= MANY) {
            failures.values().removeIf(this::expired);
        }
        failures.compute(key(username, address), (key, found) ->
                new Failures(found == null || expired(found) ? 1 : found.count() + 1, clock.instant()));
    }

    public void succeeded(String username, String address) {
        failures.remove(key(username, address));
    }

    private boolean expired(Failures found) {
        return !found.last().plus(WAIT).isAfter(clock.instant());
    }

    private static String key(String username, String address) {
        String name = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        return address + " " + name.substring(0, Math.min(name.length(), 255));
    }
}
