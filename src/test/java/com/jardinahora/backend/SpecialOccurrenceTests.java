package com.jardinahora.backend;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SpecialOccurrenceTests {

    private static final String REMOVE = """
            {"type": "REMOVE", "startDate": "2026-12-22", "endDate": "2026-12-23",
             "startTime": "07:00", "endTime": "08:15", "reason": "Primeira"}""";
    private static final String ADD = """
            {"type": "ADD", "startDate": "2026-12-22", "endDate": "2026-12-22", "startTime": "22:00",
             "endTime": "22:10", "destination": "METRO", "numberOfTrips": 2, "reason": "Segunda"}""";

    @Autowired
    private MockMvc mvc;

    private ResultActions as(String role, MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.with(user("teste").authorities(() -> role)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON));
    }

    private String create(String body) throws Exception {
        return as("ADMIN", post("/special-occurrence").content(body)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
    }

    @Test
    void adminRegistersAndEveryoneWithLoginReads() throws Exception {
        create(REMOVE);
        create(ADD);
        as("USER", get("/special-occurrence")).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].reason", contains("Primeira", "Segunda")))
                .andExpect(jsonPath("$[0].type").value("REMOVE"))
                .andExpect(jsonPath("$[0].startDate").value("2026-12-22"))
                .andExpect(jsonPath("$[0].endDate").value("2026-12-23"))
                .andExpect(jsonPath("$[0].startTime").value("07:00"))
                .andExpect(jsonPath("$[0].endTime").value("08:15"))
                .andExpect(jsonPath("$[1].destination").value("METRO"))
                .andExpect(jsonPath("$[1].numberOfTrips").value(2));
        as("DRIVER", get("/special-occurrence")).andExpect(status().isOk());
        mvc.perform(get("/special-occurrence")).andExpect(status().is3xxRedirection());
    }

    @Test
    void withoutLoginOnlyTheScheduleChangesFromTodayOnAreRead() throws Exception {
        LocalDate today = LocalDate.now(ZoneId.of("America/Fortaleza"));
        // Semanas inteiras têm sempre um dia útil.
        String body = """
                {"type": "REMOVE", "startDate": "%s", "endDate": "%s", "startTime": "%s", "endTime": "12:20", "reason": "Motivo reservado"}""";
        create(body.formatted(today.minusDays(7), today.minusDays(1), "07:00"));
        create(body.formatted(today.minusDays(7), today, "11:40"));
        create(ADD.replace("2026-12-22", next(DayOfWeek.MONDAY, today).toString()));

        String answer = mvc.perform(get("/special-occurrence/public")).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].startTime", contains("11:40", "22:00")))
                .andExpect(jsonPath("$[0].type").value("REMOVE"))
                .andExpect(jsonPath("$[0].endDate").value(today.toString()))
                .andExpect(jsonPath("$[1].destination").value("METRO"))
                .andReturn().getResponse().getContentAsString();
        for (Map<String, ?> item : JsonPath.<List<Map<String, ?>>>read(answer, "$")) {
            assertThat(item.keySet()).isEqualTo(Set.of("type", "startDate", "endDate", "startTime", "endTime", "destination", "numberOfTrips"));
        }
        as("USER", get("/special-occurrence/public")).andExpect(status().isOk());
    }

    private static LocalDate next(DayOfWeek day, LocalDate from) {
        return from.with(TemporalAdjusters.next(day));
    }

    @Test
    void publicAddressIsOnlyForReading() throws Exception {
        create(REMOVE);
        for (var request : new MockHttpServletRequestBuilder[]{post("/special-occurrence/public"), put("/special-occurrence/public"),
                delete("/special-occurrence/public"), delete("/special-occurrence/" + UUID.randomUUID())}) {
            mvc.perform(request.with(csrf()).contentType(MediaType.APPLICATION_JSON).content(REMOVE)).andExpect(status().is3xxRedirection());
        }
        as("USER", get("/special-occurrence")).andExpect(jsonPath("$[*].reason", contains("Primeira")));
    }

    @Test
    void onlyAdminWrites() throws Exception {
        String id = JsonPath.read(create(REMOVE), "$.id");
        for (String role : new String[]{"USER", "DRIVER"}) {
            as(role, post("/special-occurrence").content(ADD)).andExpect(status().isForbidden());
            as(role, delete("/special-occurrence/" + id)).andExpect(status().isForbidden());
        }
        mvc.perform(delete("/special-occurrence/" + id).with(user("teste").authorities(() -> "ADMIN")))
                .andExpect(status().isForbidden()); // sem o token CSRF
        as("USER", get("/special-occurrence")).andExpect(jsonPath("$[*].reason", contains("Primeira")));
    }

    @Test
    void deletedOccurrenceComesBackInTheSameOrder() throws Exception {
        String first = create(REMOVE);
        create(ADD);
        String path = "/special-occurrence/" + JsonPath.read(first, "$.id");
        as("ADMIN", delete(path)).andExpect(status().isNoContent());
        as("USER", get("/special-occurrence")).andExpect(jsonPath("$[*].reason", contains("Segunda")));
        as("ADMIN", delete(path)).andExpect(status().isNoContent()); // repetir não é erro
        create(first);
        as("USER", get("/special-occurrence")).andExpect(jsonPath("$[*].reason", contains("Primeira", "Segunda")));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "\"type\": \"REMOVE\"|\"type\": null",
            "\"type\": \"REMOVE\"|\"type\": \"OUTRO\"",
            "\"type\": \"REMOVE\"|\"type\": \"ADD\"",
            "\"type\": \"REMOVE\"|\"type\": \"ADD\", \"destination\": \"METRO\", \"numberOfTrips\": 0",
            "\"type\": \"REMOVE\"|\"type\": \"ADD\", \"destination\": \"METRO\", \"numberOfTrips\": 100",
            "\"endDate\": \"2026-12-23\"|\"endDate\": \"2026-12-21\"",
            "\"startDate\": \"2026-12-22\"|\"startDate\": \"2026-13-22\"",
            "2026-12-22\", \"endDate\": \"2026-12-23|2026-12-26\", \"endDate\": \"2026-12-27",
            "\"endTime\": \"08:15\"|\"endTime\": \"07:00\"",
            "\"reason\": \"Primeira\"|\"reason\": \" \""
    })
    void invalidOccurrenceIsRejected(String from, String to) throws Exception {
        as("ADMIN", post("/special-occurrence").content(REMOVE.replace(from, to))).andExpect(status().isBadRequest());
        as("USER", get("/special-occurrence")).andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void reasonHasTheSizeOfTheColumn() throws Exception {
        create(REMOVE.replace("Primeira", "a".repeat(255)));
        as("ADMIN", post("/special-occurrence").content(REMOVE.replace("Primeira", "a".repeat(256))))
                .andExpect(status().isBadRequest());
    }
}
