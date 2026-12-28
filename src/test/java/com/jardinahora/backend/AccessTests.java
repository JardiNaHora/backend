package com.jardinahora.backend;

import com.jardinahora.backend.models.User;
import com.jardinahora.backend.repositories.UserRepository;
import com.jardinahora.backend.repositories.UserRoleRepository;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Entrada por senha e retirada de acessos. Contexto próprio, sem posição simulada. */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:acesso;MODE=PostgreSQL", "app.simulate-position=false"})
@AutoConfigureMockMvc
class AccessTests {

    private static final String LOGIN = "http://localhost:3000/login?error";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private UserRepository users;
    @Autowired
    private UserRoleRepository roles;
    @Autowired
    private BCryptPasswordEncoder encoder;

    @BeforeEach
    void accounts() {
        users.deleteAll();
        create("ana@exemplo.test", "USER", "ADMIN");
        create("bia@exemplo.test", "USER", "DRIVER", "ADMIN");
        create("leo@exemplo.test", "USER");
    }

    private User create(String username, String... names) {
        User account = new User();
        account.setUsername(username);
        account.setPassword(encoder.encode("senha-certa"));
        account.setEnabled(true);
        account.setAccountNonExpired(true);
        account.setAccountNonLocked(true);
        account.setCredentialsNonExpired(true);
        account.setRoles(new HashSet<>());
        for (String name : names) account.getRoles().add(roles.findByName(name));
        return users.save(account);
    }

    private ResultActions signIn(String username, String password, String address) throws Exception {
        return mvc.perform(post("/sign-in").param("username", username).param("password", password)
                .with(request -> { request.setRemoteAddr(address); return request; }));
    }

    private MockHttpSession sessionOf(String username) throws Exception {
        HttpSession session = signIn(username, "senha-certa", "10.0.0.9")
                .andExpect(redirectedUrl("http://localhost:3000/home")).andReturn().getRequest().getSession(false);
        return (MockHttpSession) session;
    }

    private ResultActions asAdmin(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.with(user("teste").authorities(() -> "ADMIN")).with(csrf()));
    }

    private java.util.List<String> rolesOf(String username) {
        return users.findByUsername(username).getRoles().stream().map(role -> role.getName()).sorted().toList();
    }

    @Test
    void fiveWrongPasswordsBlockEvenTheRightOne() throws Exception {
        for (int i = 0; i < 5; i++) signIn("leo@exemplo.test", "errada", "10.0.0.1").andExpect(redirectedUrl(LOGIN));
        signIn("leo@exemplo.test", "senha-certa", "10.0.0.1").andExpect(redirectedUrl(LOGIN + "=limite"));
        signIn("leo@exemplo.test", "senha-certa", "10.0.0.2").andExpect(redirectedUrl("http://localhost:3000/home"));
        signIn("ana@exemplo.test", "senha-certa", "10.0.0.1").andExpect(redirectedUrl("http://localhost:3000/home"));
    }

    @Test
    void unknownAccountLooksLikeWrongPassword() throws Exception {
        for (int i = 0; i < 5; i++) signIn("ninguem@exemplo.test", "errada", "10.0.0.1").andExpect(redirectedUrl(LOGIN));
        signIn("ninguem@exemplo.test", "errada", "10.0.0.1").andExpect(redirectedUrl(LOGIN + "=limite"));
    }

    @Test
    void removedAccessIsLostAtOnceAndTheOthersStay() throws Exception {
        MockHttpSession bia = sessionOf("bia@exemplo.test");
        mvc.perform(get("/user-all").session(bia)).andExpect(status().isOk());

        asAdmin(delete("/user/bia@exemplo.test/ADMIN")).andExpect(status().isOk());

        assertThat(rolesOf("bia@exemplo.test")).containsExactly("DRIVER", "USER");
        mvc.perform(get("/user-all").session(bia)).andExpect(status().isUnauthorized());
        mvc.perform(get("/user-all").session(sessionOf("bia@exemplo.test"))).andExpect(status().isForbidden());
    }

    @Test
    void theLastAdminStays() throws Exception {
        asAdmin(delete("/user/bia@exemplo.test/ADMIN")).andExpect(status().isOk());
        asAdmin(delete("/user/ana@exemplo.test/ADMIN")).andExpect(status().isConflict());
        String id = users.findByUsername("ana@exemplo.test").getId().toString();
        asAdmin(delete("/user/" + id)).andExpect(status().isConflict());
        asAdmin(put("/user/" + id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\": \"ana@exemplo.test\", \"password\": \"outra-senha\", \"role\": \"USER\"}"))
                .andExpect(status().isConflict());
        assertThat(rolesOf("ana@exemplo.test")).containsExactly("ADMIN", "USER");
        asAdmin(delete("/user/bia@exemplo.test/DRIVER")).andExpect(status().isOk());
    }

    @Test
    void basicAccessUnknownRoleAndUnknownPersonAreRefused() throws Exception {
        asAdmin(delete("/user/leo@exemplo.test/USER")).andExpect(status().isBadRequest());
        asAdmin(delete("/user/leo@exemplo.test/NAOEXISTE")).andExpect(status().isBadRequest());
        asAdmin(delete("/user/ninguem@exemplo.test/ADMIN")).andExpect(status().isNotFound());
        assertThat(rolesOf("leo@exemplo.test")).containsExactly("USER");
    }

    @Test
    void invalidRoleInAnUpdateChangesNothing() throws Exception {
        String id = users.findByUsername("leo@exemplo.test").getId().toString();
        asAdmin(put("/user/" + id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\": \"trocado@exemplo.test\", \"password\": \"outra-senha\", \"role\": \"NAOEXISTE\"}"))
                .andExpect(status().isBadRequest());
        assertThat(users.findByUsername("leo@exemplo.test")).isNotNull();
    }

    @Test
    void withoutSignalThereIsNoPosition() throws Exception {
        mvc.perform(get("/position")).andExpect(status().isNoContent()).andExpect(content().string(""));
    }
}
