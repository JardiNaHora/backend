package com.jardinahora.backend.services;

import com.jardinahora.backend.dtos.VehicleLocationDTO;
import com.jardinahora.backend.repositories.EmbeddedSystemRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

/**
 * Posição atual da Jardineira. Vale a última recebida do sistema embarcado. Sem dado recente, não há posição.
 * Só com app.simulate-position ligado (demonstração e testes), devolve uma simulada, marcada como simulada.
 */
@Service
public class PositionService {

    public record Position(double lat, double lng, String destination, boolean simulated, Instant updatedAt, UUID vehicleId) {
    }

    static final Duration FRESH = Duration.ofSeconds(30);
    static final long TRIP_SECONDS = 120;
    static final long STOP_SECONDS = 15;

    // Linha aproximada entre os dois pontos do mapa do painel; não segue as ruas.
    static final double[][] ROUTE = {{-3.871737, -38.612374}, {-3.869545, -38.61568}, {-3.867573, -38.619985}};

    /** Estação Virgílio Távora. */
    public static final double[] METRO = ROUTE[ROUTE.length - 1];

    private final EmbeddedSystemRepository readings;
    private final Clock clock;
    private final boolean simulate;

    @Autowired
    public PositionService(EmbeddedSystemRepository readings, @Value("${app.simulate-position:false}") boolean simulate) {
        this(readings, Clock.systemUTC(), simulate);
    }

    PositionService(EmbeddedSystemRepository readings, Clock clock, boolean simulate) {
        this.readings = readings;
        this.clock = clock;
        this.simulate = simulate;
    }

    public Optional<Position> current() {
        Instant now = clock.instant();
        // Com mais de um veículo enviando, vale sempre o mesmo: o ônibus não pula de um para outro no mapa.
        return readings.findByVehicleRemovedAtIsNullAndDataCollectionTimeBetweenOrderByDataCollectionTimeDesc(
                        Date.from(now.minus(FRESH)), Date.from(now.plus(FRESH))).stream()
                .map(VehicleLocationDTO::fromEmbeddedSystem)
                .filter(location -> location.latitude() != null && location.longitude() != null)
                .map(location -> new Position(location.latitude(), location.longitude(), null, false,
                        location.lastUpdate().toInstant(), location.vehicleId()))
                .min(Comparator.comparing(Position::vehicleId))
                .or(() -> simulate ? Optional.of(simulate(now)) : Optional.empty());
    }

    private static Position simulate(Instant now) {
        long leg = TRIP_SECONDS + STOP_SECONDS;
        long moment = Math.floorMod(now.getEpochSecond(), 2 * leg);
        boolean toMetro = moment < leg;
        double progress = Math.min(1.0, (double) (moment % leg) / TRIP_SECONDS);
        double along = (toMetro ? progress : 1 - progress) * (ROUTE.length - 1);
        int from = Math.min((int) along, ROUTE.length - 2);
        double part = along - from;
        double lat = ROUTE[from][0] + (ROUTE[from + 1][0] - ROUTE[from][0]) * part;
        double lng = ROUTE[from][1] + (ROUTE[from + 1][1] - ROUTE[from][1]) * part;
        return new Position(lat, lng, toMetro ? "METRO" : "CAMPUS", true, now, null);
    }
}
