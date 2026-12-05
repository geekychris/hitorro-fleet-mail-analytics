/*
 * Copyright (c) 2006-2026 Chris Collins
 */
package com.hitorro.fleet.mailanalytics;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * HITORRO-23: with no extra configuration the API must not allow any origin
 * and must refuse unauthenticated callers.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:mailanalytics-secure;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecureByDefaultTest {

    @Autowired
    MockMvc mvc;

    @Test
    void defaultConfigSendsNoWildcardCorsHeader() throws Exception {
        MvcResult res = mvc.perform(options("/api/health")
                        .header("Origin", "https://evil.example")
                        .header("Access-Control-Request-Method", "GET"))
                .andReturn();
        assertThat(res.getResponse().getHeader("Access-Control-Allow-Origin"))
                .as("ACAO header on default config").isNull();
    }

    @Test
    void unauthenticatedApiCallIsRefused() throws Exception {
        MvcResult res = mvc.perform(get("/api/suggestions")).andReturn();
        assertThat(res.getResponse().getStatus()).isEqualTo(401);
    }

    @Test
    void unauthenticatedPostIsRefused() throws Exception {
        MvcResult res = mvc.perform(post("/api/suggestions/1/implemented")).andReturn();
        assertThat(res.getResponse().getStatus()).isEqualTo(401);
    }

    @Test
    void noTokenConfiguredFailsClosedEvenWithABearerHeader() throws Exception {
        MvcResult res = mvc.perform(get("/api/suggestions").header("Authorization", "Bearer ")).andReturn();
        assertThat(res.getResponse().getStatus()).isEqualTo(401);
    }

    @Test
    void healthStaysOpen() throws Exception {
        MvcResult res = mvc.perform(get("/actuator/health")).andReturn();
        assertThat(res.getResponse().getStatus()).isEqualTo(200);
    }
}
