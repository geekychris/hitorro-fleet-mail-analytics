/*
 * Copyright (c) 2006-2026 Chris Collins
 */
package com.hitorro.fleet.mailanalytics;

import com.hitorro.fleet.mailanalytics.config.CorsConfig;
import com.hitorro.fleet.mailanalytics.config.MailAnalyticsProperties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** HITORRO-23: bearer-token behaviour and the wildcard-CORS guard. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:mailanalytics-auth;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "mailanalytics.security.api-token=s3cret",
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiTokenAuthTest {

    @Autowired MockMvc mvc;

    @Test
    void wrongTokenIsRefused() throws Exception {
        mvc.perform(get("/api/suggestions").header("Authorization", "Bearer nope")).andExpect(status().isUnauthorized());
    }

    @Test
    void correctTokenIsAccepted() throws Exception {
        mvc.perform(get("/api/suggestions").header("Authorization", "Bearer s3cret")).andExpect(status().isOk());
    }

    @Test
    void wildcardCorsOriginIsRejected() {
        MailAnalyticsProperties p = new MailAnalyticsProperties();
        p.getCors().setAllowedOrigins("*");
        assertThatThrownBy(() -> new CorsConfig(p)).isInstanceOf(IllegalStateException.class);
        assertThat(new MailAnalyticsProperties().getCors().getAllowedOrigins()).isEmpty();
    }
}
