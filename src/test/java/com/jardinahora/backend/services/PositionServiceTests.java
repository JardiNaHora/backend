package com.jardinahora.backend.services;

import com.jardinahora.backend.models.EmbeddedSystem;
import com.jardinahora.backend.models.Vehicle;
import com.jardinahora.backend.repositories.EmbeddedSystemRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PositionServiceTests {

    private static class ManualClock extends Clock {
        private Instant now = Instant.EPOCH;

        void at(long second) { now = Instant.ofEpochSecond(second); }

        @Override public Instant instant() { return now; }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
    }

    private final EmbeddedSystemRepository readings = mock(EmbeddedSystemRepository.class);
    private final ManualClock clock = new ManualClock();
    private final PositionService service = new PositionService(readings, clock, true);

    private void expectAt(long second, double[] point, String destination) {
        clock.at(second);
        var position = service.current().orElseThrow();
        assertThat(position.lat()).isCloseTo(point[0], within(1e-9));
        assertThat(position.lng()).isCloseTo(point[1], within(1e-9));
        assertThat(position.destination()).isEqualTo(destination);
        assertThat(position.simulated()).isTrue();
    }

    @Test
    void simulationGoesToTheMetroAndComesBack() {
        expectAt(0, PositionService.ROUTE[0], "METRO");
        expectAt(60, PositionService.ROUTE[1], "METRO");
        expectAt(130, PositionService.ROUTE[2], "METRO");
        expectAt(135, PositionService.ROUTE[2], "CAMPUS");
        expectAt(260, PositionService.ROUTE[0], "CAMPUS");
        expectAt(270, PositionService.ROUTE[0], "METRO");
    }

    @Test
    void vehicleReadingWinsAndBrokenCoordinatesDoNot() {
        clock.at(1000);
        EmbeddedSystem reading = reading(UUID.randomUUID(), 990, "-3.8,-38.6");
        when(readings.findByVehicleRemovedAtIsNullAndDataCollectionTimeBetweenOrderByDataCollectionTimeDesc(any(), any()))
                .thenReturn(List.of(reading));
        assertThat(service.current().orElseThrow().simulated()).isFalse();
        assertThat(service.current().orElseThrow().lat()).isEqualTo(-3.8);
        reading.setGpsPosition("sem sinal");
        assertThat(service.current().orElseThrow().simulated()).isTrue();
    }

    private static EmbeddedSystem reading(UUID vehicleId, long second, String gps) {
        Vehicle vehicle = new Vehicle();
        vehicle.setId(vehicleId);
        EmbeddedSystem reading = new EmbeddedSystem();
        reading.setVehicle(vehicle);
        reading.setDataCollectionTime(new Date(second * 1000));
        reading.setGpsPosition(gps);
        return reading;
    }

    @Test
    void withoutSimulationThereIsNoInventedPosition() {
        assertThat(new PositionService(readings, clock, false).current()).isEmpty();
    }

    @Test
    void withTwoVehiclesSendingThePositionStaysOnTheSameOne() {
        clock.at(1000);
        UUID first = new UUID(0, 1), second = new UUID(0, 2);
        for (long latest : new long[]{0, 1}) {
            when(readings.findByVehicleRemovedAtIsNullAndDataCollectionTimeBetweenOrderByDataCollectionTimeDesc(any(), any()))
                    .thenReturn(List.of(reading(latest == 0 ? first : second, 999, "-3.8,-38.6"),
                            reading(latest == 0 ? second : first, 998, "-3.8,-38.6"), reading(first, 990, "-3.7,-38.6")));
            var position = service.current().orElseThrow();
            assertThat(position.vehicleId()).isEqualTo(first);
            assertThat(position.updatedAt()).isEqualTo(Instant.ofEpochSecond(latest == 0 ? 999 : 998));
        }
    }
}
