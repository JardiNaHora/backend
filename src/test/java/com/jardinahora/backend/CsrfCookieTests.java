package com.jardinahora.backend;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Contexto próprio: o csrf() dos outros testes troca o repositório de tokens do contexto. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:csrf;MODE=PostgreSQL")
@AutoConfigureMockMvc
class CsrfCookieTests {

    @Autowired
    private MockMvc mvc;

    @Test
    void panelReceivesTheTokenAndSendsItBack() throws Exception {
        var cookie = mvc.perform(get("/position")).andExpect(status().isOk())
                .andExpect(cookie().path("XSRF-TOKEN", "/")).andExpect(cookie().httpOnly("XSRF-TOKEN", false))
                .andReturn().getResponse().getCookie("XSRF-TOKEN");
        mvc.perform(post("/travel").cookie(cookie)).andExpect(status().isForbidden());
        // Com o token, a API chega à regra de acesso e pede login.
        mvc.perform(post("/travel").cookie(cookie).header("X-XSRF-TOKEN", cookie.getValue()))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("http://localhost:3000/login"));
    }
}
