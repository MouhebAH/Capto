package com.capto.task;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.cloud.config.enabled=false",
        "CONFIG_SOURCE=file:../config-service/src/main/resources/configurations/",
        "eureka.client.enabled=false"})
@AutoConfigureMockMvc
@Testcontainers
class EngagementApiIT {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private JsonMapper json;

    @BeforeEach
    void emptyTable() {
        jdbc.update("DELETE FROM engagement");
    }

    @Test
    void storesTheDeadlineInUtc() throws Exception {
        String id = create("Submit the report", "2026-12-31T23:59:00+01:00");

        mvc.perform(get("/engagements/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Submit the report"))
                .andExpect(jsonPath("$.dueAt").value("2026-12-31T22:59:00Z"))
                .andExpect(jsonPath("$.priority").value("HIGH"))
                .andExpect(jsonPath("$.status").value("OPEN"));
    }

    @Test
    void creatingTheSameIdTwiceStoresOneEngagement() throws Exception {
        String request = """
                {"id": "%s", "title": "Submit the report", "dueAt": "2026-12-31T22:59:00Z", "priority": "HIGH"}
                """.formatted(UUID.randomUUID());

        for (int attempt = 0; attempt < 2; attempt++) {
            mvc.perform(post("/engagements").contentType(MediaType.APPLICATION_JSON).content(request))
                    .andExpect(status().isCreated());
        }

        assertThat(jdbc.queryForObject("SELECT count(*) FROM engagement", Integer.class)).isEqualTo(1);
    }

    @Test
    void sortsByDeadlineAndFiltersByStatus() throws Exception {
        String presentation = create("Present the project", "2027-01-06T08:00:00Z");
        String report = create("Submit the report", "2026-12-31T22:59:00Z");
        String repository = create("Publish the repository", "2026-12-30T22:59:00Z");
        mvc.perform(post("/engagements/{id}/complete", repository)).andExpect(status().isOk());

        mvc.perform(get("/engagements").param("status", "OPEN"))
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.items[0].id").value(report))
                .andExpect(jsonPath("$.items[1].id").value(presentation));
        mvc.perform(get("/engagements").param("page", "1").param("size", "2"))
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(presentation));
    }

    @Test
    void locksACompletedEngagementUntilItIsReopened() throws Exception {
        String id = create("Submit the report", "2026-12-31T22:59:00Z");
        String edit = body("Submit the final report", "2026-12-31T20:00:00Z");

        mvc.perform(post("/engagements/{id}/complete", id))
                .andExpect(jsonPath("$.status").value("DONE"))
                .andExpect(jsonPath("$.completedAt").isNotEmpty());
        mvc.perform(put("/engagements/{id}", id).contentType(MediaType.APPLICATION_JSON).content(edit))
                .andExpect(status().isConflict());
        mvc.perform(post("/engagements/{id}/reopen", id))
                .andExpect(jsonPath("$.status").value("OPEN"));
        mvc.perform(put("/engagements/{id}", id).contentType(MediaType.APPLICATION_JSON).content(edit))
                .andExpect(status().isOk());

        mvc.perform(get("/engagements/{id}", id))
                .andExpect(jsonPath("$.title").value("Submit the final report"))
                .andExpect(jsonPath("$.dueAt").value("2026-12-31T20:00:00Z"))
                .andExpect(jsonPath("$.completedAt").isEmpty());
    }

    @Test
    void deletesAnEngagement() throws Exception {
        String id = create("Submit the report", "2026-12-31T22:59:00Z");

        mvc.perform(delete("/engagements/{id}", id)).andExpect(status().isNoContent());
        mvc.perform(delete("/engagements/{id}", id)).andExpect(status().isNotFound());

        assertThat(jdbc.queryForObject("SELECT count(*) FROM engagement", Integer.class)).isZero();
    }

    private String create(String title, String dueAt) throws Exception {
        String response = mvc.perform(post("/engagements")
                        .contentType(MediaType.APPLICATION_JSON).content(body(title, dueAt)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(response).get("id").asString();
    }

    private static String body(String title, String dueAt) {
        return """
                {"title": "%s", "dueAt": "%s", "priority": "HIGH"}
                """.formatted(title, dueAt);
    }
}
