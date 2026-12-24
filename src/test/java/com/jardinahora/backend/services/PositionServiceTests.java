package com.jardinahora.backend.services;

import com.jardinahora.backend.models.EmbeddedSystem;
import com.jardinahora.backend.repositories.EmbeddedSystemRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.Optional;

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
    private final PositionService service = new PositionService(readings, clock);

    private void expectAt(long second, double[] point, String destination) {
        clock.at(second);
        var position = service.current();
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
        EmbeddedSystem reading = new EmbeddedSystem();
        reading.setDataCollectionTime(new Date(990_000));
        when(readings.findFirstByDataCollectionTimeBetweenOrderByDataCollectionTimeDesc(any(), any()))
                .thenReturn(Optional.of(reading));
        reading.setGpsPosition("-3.8,-38.6");
        assertThat(service.current().simulated()).isFalse();
        assertThat(service.current().lat()).isEqualTo(-3.8);
        reading.setGpsPosition("sem sinal");
        assertThat(service.current().simulated()).isTrue();
    }
}
