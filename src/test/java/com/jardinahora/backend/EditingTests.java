package com.jardinahora.backend;

import com.jardinahora.backend.models.EmbeddedSystem;
import com.jardinahora.backend.models.Travel;
import com.jardinahora.backend.models.User;
import com.jardinahora.backend.dtos.DeviceTokenDTO;
import com.jardinahora.backend.repositories.*;
import com.jardinahora.backend.services.PushNotificationService;
import com.jardinahora.backend.services.impl.PushNotificationServiceImpl;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.closeTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.hamcrest.Matchers.empty;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Corrigir e apagar veículos e viagens, e os avisos de proximidade. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class EditingTests {

    private static final String VEHICLE = """
            {"type": "ONIBUS", "name": "Jardineira 9", "plate": "AAA0A09", "passengers": 35}""";
    private static final String TRAVEL = """
            {"driver": "Rita Exemplo", "vehicle": "Jardineira 9", "date": "23/12/2026", "startTime": "23/12/2026 21:45",
             "endTime": "23/12/2026 22:00", "distanceTraveled": 2, "numberOfTrips": 1}""";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private VehicleRepository vehicles;
    @Autowired
    private EntityManager entities;
    @Autowired
    private TravelRepository travels;
    @Autowired
    private EmbeddedSystemRepository readings;
    @Autowired
    private UserRepository users;
    @Autowired
    private NotificationRepository notifications;
    @Autowired
    private PushNotificationService push;

    private ResultActions admin(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.with(user("teste").authorities(() -> "ADMIN")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON));
    }

    private String create(String path, String body) throws Exception {
        return path + "/" + JsonPath.read(admin(post(path).content(body)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.version").value(0)).andReturn().getResponse().getContentAsString(), "$.id");
    }

    private static String withVersion(String body, int version) {
        return body.replace("}", ", \"version\": " + version + "}");
    }

    @Test
    void vehicleWithHistoryIsHiddenAndComesBack() throws Exception {
        String path = create("/vehicle", VEHICLE);
        UUID id = UUID.fromString(path.substring(9));
        EmbeddedSystem reading = new EmbeddedSystem();
        reading.setVehicle(vehicles.findById(id).orElseThrow());
        reading.setGpsPosition("-3.87,-38.61");
        reading.setDataCollectionTime(new Date());
        readings.saveAndFlush(reading);

        admin(delete(path)).andExpect(status().isOk());
        admin(get("/vehicle")).andExpect(jsonPath("$.content[?(@.name == 'Jardineira 9')]", empty()));
        admin(get(path)).andExpect(status().isNotFound());
        admin(put(path).content(VEHICLE)).andExpect(status().isNotFound());
        admin(get("/vehicle/all/current-locations")).andExpect(jsonPath("$[?(@.vehicleName == 'Jardineira 9')]", empty()));

        admin(post(path + "/restore")).andExpect(status().isOk());
        admin(get(path)).andExpect(status().isOk()).andExpect(jsonPath("$.plate").value("AAA0A09"))
                .andExpect(jsonPath("$.removedAt").doesNotExist());
        admin(get("/vehicle/all/current-locations")).andExpect(jsonPath("$[?(@.vehicleName == 'Jardineira 9')]", hasSize(1)));
        admin(post("/vehicle/" + UUID.randomUUID() + "/restore")).andExpect(status().isNotFound());
    }

    @Test
    void removedTravelComesBackEvenWhenTodaysRulesWouldRefuseIt() throws Exception {
        Travel old = new Travel();
        old.setDriver("Rita Exemplo");
        old.setDate(new Date(1700000000000L));
        old.setStartTime(new Date(1700003600000L)); // termina antes de começar, sem veículo
        old.setEndTime(new Date(1700000000000L));
        old.setNumberOfTrips(3);
        String path = "/travel/" + travels.saveAndFlush(old).getId();
        String range = "/travel/byDateRange?startDate=14/11/2023&endDate=15/11/2023";
        admin(get(range)).andExpect(jsonPath("$", hasSize(1)));

        admin(delete(path)).andExpect(status().isOk());
        entities.clear(); // cada pedido real começa sem memória do anterior
        admin(get(path)).andExpect(status().isNotFound());
        admin(get(range)).andExpect(jsonPath("$", hasSize(0)));
        admin(delete(path)).andExpect(status().isNotFound());
        mvc.perform(post(path + "/restore").with(user("rita").authorities(() -> "USER")).with(csrf())).andExpect(status().isForbidden());

        admin(post(path + "/restore")).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(path.substring(8)))
                .andExpect(jsonPath("$.numberOfTrips").value(3)).andExpect(jsonPath("$.vehicle").value(nullValue()))
                .andExpect(jsonPath("$.removedAt").doesNotExist());
        admin(post(path + "/restore")).andExpect(status().isOk());
        admin(get(range)).andExpect(jsonPath("$", hasSize(1)));
        admin(post("/travel/" + UUID.randomUUID() + "/restore")).andExpect(status().isNotFound());
    }

    @Test
    void hoursDoNotDependOnTheServerTimeZone() throws Exception {
        String path = create("/travel", TRAVEL);
        admin(get(path)).andExpect(jsonPath("$.startTime", startsWith("2026-12-23T21:45")))
                .andExpect(jsonPath("$.endTime", startsWith("2026-12-23T22:00")));
    }

    @ParameterizedTest
    @CsvSource({"/vehicle, AAA0A09, BBB1B11, $.plate", "/travel, Rita Exemplo, Carlos Exemplo, $.driver"})
    void secondPersonDoesNotOverwriteTheFirst(String kind, String before, String after, String field) throws Exception {
        String body = kind.equals("/vehicle") ? VEHICLE : TRAVEL;
        String path = create(kind, body);
        admin(put(path).content(withVersion(body.replace(before, after), 0))).andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1));
        admin(put(path).content(withVersion(body, 0))).andExpect(status().isConflict());
        admin(get(path)).andExpect(jsonPath(field).value(after));
        // Um painel antigo não envia a versão: continua gravando como antes.
        admin(put(path).content(body)).andExpect(status().isOk()).andExpect(jsonPath(field).value(before));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "23/12/2026 22:00|23/12/2026 22:01", "23/12/2026 22:00|23/12/2026 21:45", "23/12/2026 22:00|24/12/2026 21:50",
            "23/12/2026 21:45|23/12/2026 06:59", "23/12/2026|26/12/2026", "Rita Exemplo| "
    })
    void impossibleTravelIsRejected(String from, String to) throws Exception {
        admin(post("/travel").content(TRAVEL.replace(from, to == null ? "" : to))).andExpect(status().isBadRequest());
    }

    @Test
    void arrivalEstimateGoesToTheStationOfTheMap() throws Exception {
        String path = create("/vehicle", VEHICLE);
        EmbeddedSystem reading = new EmbeddedSystem();
        reading.setVehicle(vehicles.findById(UUID.fromString(path.substring(9))).orElseThrow());
        reading.setGpsPosition("-3.871737,-38.612374");
        reading.setDataCollectionTime(new Date());
        readings.saveAndFlush(reading);
        admin(get(path + "/arrival-estimate")).andExpect(status().isOk())
                .andExpect(jsonPath("$.destinationLatitude").value(-3.867573))
                .andExpect(jsonPath("$.distanceKm", closeTo(0.96, 0.05)));
    }

    @Test
    void proximityWarnsOnceAndOnlyTheOwnerRemovesTheToken() throws Exception {
        User ana = person("ana-aviso@exemplo.test"), leo = person("leo-aviso@exemplo.test");
        push.registerDeviceToken(ana, new DeviceTokenDTO("token-da-ana", "web", "1", -3.87, -38.61, true));
        UUID vehicle = UUID.fromString(create("/vehicle", VEHICLE).substring(9));
        PushNotificationServiceImpl direct = AopTestUtils.getUltimateTargetObject(push); // sem outra linha de execução
        for (int i = 0; i < 3; i++) direct.checkProximityAndNotify(vehicle, -3.87, -38.61);
        assertThat(notifications.countByUserAndIsReadFalse(ana)).isEqualTo(1);

        assertThat(push.unregisterDeviceToken(leo, "token-da-ana").getCode()).isEqualTo("404");
        assertThat(push.unregisterDeviceToken(ana, "token-da-ana").getCode()).isEqualTo("200");
    }

    private User person(String username) {
        User person = new User();
        person.setUsername(username);
        return users.save(person);
    }
}
