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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;

/** HITORRO-23: the explicit, documented CORS opt-in echoes only the listed origin. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:mailanalytics-cors;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "mailanalytics.security.api-token=s3cret",
        "mailanalytics.cors.allowed-origins=http://localhost:5173",
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CorsOptInTest {

    @Autowired MockMvc mvc;

    private String acao(String origin) throws Exception {
        MvcResult r = mvc.perform(options("/api/suggestions")
                .header("Origin", origin)
                .header("Access-Control-Request-Method", "GET")).andReturn();
        return r.getResponse().getHeader("Access-Control-Allow-Origin");
    }

    @Test
    void listedOriginIsAllowedButNotAsWildcard() throws Exception {
        assertThat(acao("http://localhost:5173")).isEqualTo("http://localhost:5173");
    }

    @Test
    void otherOriginGetsNoHeader() throws Exception {
        assertThat(acao("https://evil.example")).isNull();
    }
}
