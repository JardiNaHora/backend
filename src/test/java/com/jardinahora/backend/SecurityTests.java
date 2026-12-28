package com.jardinahora.backend;

import com.jardinahora.backend.models.User;
import com.jardinahora.backend.models.Vehicle;
import com.jardinahora.backend.repositories.UserRepository;
import com.jardinahora.backend.repositories.UserRoleRepository;
import com.jardinahora.backend.repositories.VehicleRepository;
import com.jardinahora.backend.services.oauth2.OAuth2GithubUser;
import com.jardinahora.backend.services.oauth2.OAuth2GoogleUser;
import com.jardinahora.backend.services.oauth2.OAuth2UserDetails;
import com.jardinahora.backend.services.oauth2.security.CustomOAuth2UserDetailService;
import com.jardinahora.backend.services.oauth2.security.OAuth2UserDetailCustom;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityTests {

    // A permissão é conferida depois da validação do corpo: um corpo inválido daria 400 e esconderia a falha.
    private static final Map<String, String> VALID_BODIES = Map.of(
            "user", """
                    {"username": "nova@exemplo.test", "password": "segredo", "role": "USER"}""",
            "travel", """
                    {"driver": "Teste", "vehicle": "Teste", "date": "23/12/2026", "startTime": "23/12/2026 08:00",
                     "endTime": "23/12/2026 09:00", "distanceTraveled": 1, "numberOfTrips": 1}""",
            "trip", """
                    {"route": "Campus → Estação Virgílio Távora"}""",
            "vehicle", """
                    {"type": "JARDINEIRA", "name": "Teste", "plate": "AAA0A00", "passengers": 35}""");

    @Autowired
    private MockMvc mvc;
    @Autowired
    private UserRepository users;
    @Autowired
    private UserRoleRepository roles;
    @Autowired
    private VehicleRepository vehicles;
    @Autowired
    private CustomOAuth2UserDetailService oauth;

    private User target;

    @BeforeEach
    void createUser() {
        users.deleteAll();
        target = new User();
        target.setUsername("pessoa@exemplo.test");
        target.setPassword("segredo-de-teste");
        target.setProviderId("google");
        target.setRoles(new HashSet<>());
        target.getRoles().add(roles.findByName("USER"));
        target = users.save(target);
    }

    private static MockHttpServletRequestBuilder as(String role, MockHttpServletRequestBuilder request) {
        return request.with(user("teste").authorities(() -> role));
    }

    private boolean targetIsAdmin() {
        return users.findByUsername("pessoa@exemplo.test").getRoles().stream().anyMatch(r -> r.getName().equals("ADMIN"));
    }

    @Test
    void commonUserCannotPromoteAnyone() throws Exception {
        mvc.perform(as("USER", post("/user/pessoa@exemplo.test/ADMIN")).with(csrf())).andExpect(status().isForbidden());
        assertThat(targetIsAdmin()).isFalse();
    }

    @Test
    void adminPromotesAndUnknownRoleIsRejected() throws Exception {
        mvc.perform(as("ADMIN", post("/user/pessoa@exemplo.test/NAOEXISTE")).with(csrf())).andExpect(status().isBadRequest());
        mvc.perform(as("ADMIN", post("/user/pessoa@exemplo.test/ADMIN")).with(csrf())).andExpect(status().isOk());
        assertThat(targetIsAdmin()).isTrue();
    }

    @ParameterizedTest
    @CsvSource({
            "GET,/user-all", "GET,/api/check-register/pessoa@exemplo.test", "POST,/user", "GET,/admin/get",
            "GET,/admin/reports/trips-count", "POST,/travel", "POST,/trip", "POST,/vehicle", "POST,/vehicle/{id}/restore", "DELETE,/user/pessoa@exemplo.test/ADMIN",
            "PUT,/user/{id}", "PUT,/travel/{id}", "PUT,/trip/{id}", "PUT,/vehicle/{id}",
            "DELETE,/user/{id}", "DELETE,/travel/{id}", "DELETE,/travel/byDate/2023-12-01", "DELETE,/trip/{id}", "DELETE,/vehicle/{id}"
    })
    void commonUserIsBlocked(String method, String path) throws Exception {
        String url = path.replace("{id}", UUID.randomUUID().toString());
        mvc.perform(as("USER", request(HttpMethod.valueOf(method), url)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(VALID_BODIES.getOrDefault(path.split("/")[1], "{}")))
                .andExpect(status().isForbidden());
    }

    @Test
    void commonUserStillReadsTravels() throws Exception {
        mvc.perform(as("USER", get("/travel"))).andExpect(status().isOk());
        mvc.perform(as("USER", get("/vehicle"))).andExpect(status().isOk());
    }

    @Test
    void travelKeepsItsDatesAndIsListedAndDeletedByDate() throws Exception {
        mvc.perform(as("ADMIN", post("/travel")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(VALID_BODIES.get("travel"))).andExpect(status().isCreated())
                .andExpect(jsonPath("$.date").isNotEmpty()).andExpect(jsonPath("$.startTime").isNotEmpty())
                .andExpect(jsonPath("$.driver").value("Teste"));
        mvc.perform(as("USER", get("/travel/distinctDates"))).andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").value(org.hamcrest.Matchers.startsWith("2026-12-23")));
        mvc.perform(as("ADMIN", delete("/travel/byDate/2026-12-23")).with(csrf())).andExpect(status().isOk());
        mvc.perform(as("USER", get("/travel/byDate/2026-12-23"))).andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void adminDeletesUser() throws Exception {
        mvc.perform(as("ADMIN", delete("/user/" + target.getId())).with(csrf())).andExpect(status().isOk());
        assertThat(users.findById(target.getId())).isEmpty();
    }

    @Test
    void passwordNeverLeavesTheApi() throws Exception {
        mvc.perform(as("ADMIN", get("/user-all"))).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("segredo-de-teste"))));
        var principal = new OAuth2UserDetailCustom(target.getId(), "pessoa@exemplo.test", "segredo-de-teste",
                List.of(new SimpleGrantedAuthority("USER")));
        mvc.perform(get("/home/auth").with(user(principal))).andExpect(status().isOk())
                .andExpect(jsonPath("$.isAuthenticated").value(true))
                .andExpect(jsonPath("$.roles[0].authority").value("USER"))
                .andExpect(jsonPath("$.auth").doesNotExist())
                .andExpect(content().string(not(containsString("segredo-de-teste"))));
    }

    @Test
    void visitorIsNotAuthenticated() throws Exception {
        mvc.perform(get("/home/auth")).andExpect(status().isOk()).andExpect(jsonPath("$.isAuthenticated").value(false));
    }

    @Test
    void writingWithoutCsrfTokenIsBlocked() throws Exception {
        mvc.perform(as("ADMIN", post("/user/pessoa@exemplo.test/ADMIN"))).andExpect(status().isForbidden());
        assertThat(targetIsAdmin()).isFalse();
    }

    @Test
    void onlyTheDeviceKeySendsPositionAndAnyoneReadsIt() throws Exception {
        Vehicle vehicle = new Vehicle();
        vehicle.setName("JARDINEIRA-TESTE");
        vehicle.setPassengers(35);
        vehicle = vehicles.save(vehicle);
        String body = "{\"vehicleId\": \"" + vehicle.getId() + "\", \"gpsPosition\": \"-3.87,-38.61\","
                + " \"gyroscopeSensor\": 0, \"accelerometerSensor\": 0}";

        mvc.perform(get("/position")).andExpect(status().isOk()).andExpect(jsonPath("$.simulated").value(true));
        mvc.perform(post("/api/embedded-system/data").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/embedded-system/data").header("X-Device-Key", "errada")
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isUnauthorized());
        mvc.perform(get("/position")).andExpect(jsonPath("$.simulated").value(true));

        mvc.perform(post("/api/embedded-system/data").header("X-Device-Key", "chave-de-teste")
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isCreated());
        mvc.perform(get("/position")).andExpect(jsonPath("$.simulated").value(false))
                .andExpect(jsonPath("$.lat").value(-3.87)).andExpect(jsonPath("$.lng").value(-38.61));
    }

    @Test
    void emptyDatabaseGetsRolesButNoKnownAccount() {
        assertThat(roles.findByName("USER")).isNotNull();
        assertThat(roles.findByName("DRIVER")).isNotNull();
        assertThat(roles.findByName("ADMIN")).isNotNull();
        assertThat(users.findByUsername("dev@jardinahora.local")).isNull();
    }

    @Test
    void onlyTheConfiguredGoogleAccountStartsAsAdmin() {
        assertThat(loginRoles("google", new OAuth2GoogleUser(Map.of("email", "admin@exemplo.test")))).contains("ADMIN");
        assertThat(loginRoles("google", new OAuth2GoogleUser(Map.of("email", "outra@exemplo.test")))).containsExactly("USER");
        assertThat(loginRoles("github", new OAuth2GithubUser(Map.of("login", "admin@exemplo.test")))).containsExactly("USER");
    }

    private List<String> loginRoles(String provider, OAuth2UserDetails details) {
        var registration = CommonOAuth2Provider.GOOGLE
                .getBuilder(provider).clientId("teste").clientSecret("teste").build();
        var token = new OAuth2AccessToken(
                OAuth2AccessToken.TokenType.BEARER, "teste", null, null);
        var request = new OAuth2UserRequest(registration, token);
        return oauth.registerNewOAuth2UserDetail(request, details).getRoles().stream().map(r -> r.getName()).toList();
    }
}
