package com.capto.task;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.UUID;

import static com.capto.task.SignedInUser.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class EngagementApiIT {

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

    @Test
    void measuresTheDeadlinesMetByEachUser() throws Exception {
        mvc.perform(get("/statistics"))
                .andExpect(jsonPath("$.settled").value(0))
                .andExpect(jsonPath("$.onTime").value(0));
        String onTime = create("Submit the report", "2126-12-31T22:59:00Z");
        String late = create("Return the book", "2026-01-06T08:00:00Z");
        create("Pay the invoice", "2026-01-07T08:00:00Z");
        create("Present the project", "2127-01-06T08:00:00Z");
        for (String id : List.of(onTime, late)) {
            mvc.perform(post("/engagements/{id}/complete", id)).andExpect(status().isOk());
        }

        mvc.perform(get("/statistics"))
                .andExpect(jsonPath("$.settled").value(3))
                .andExpect(jsonPath("$.onTime").value(1));
        mvc.perform(get("/statistics").with(as("sarra"))).andExpect(jsonPath("$.settled").value(0));
        mvc.perform(get("/statistics").with(anonymous())).andExpect(status().isUnauthorized());
    }

    @Test
    void hidesTheEngagementsOfAnotherUser() throws Exception {
        String id = create("Submit the report", "2026-12-31T22:59:00Z");
        String edit = body("Stolen", "2026-12-31T20:00:00Z");

        mvc.perform(get("/engagements").with(as("sarra"))).andExpect(jsonPath("$.total").value(0));
        mvc.perform(get("/engagements").param("status", "OPEN").with(as("sarra")))
                .andExpect(jsonPath("$.total").value(0));
        mvc.perform(get("/engagements/{id}", id).with(as("sarra"))).andExpect(status().isNotFound());
        mvc.perform(put("/engagements/{id}", id).with(as("sarra"))
                .contentType(MediaType.APPLICATION_JSON).content(edit)).andExpect(status().isNotFound());
        mvc.perform(post("/engagements/{id}/complete", id).with(as("sarra"))).andExpect(status().isNotFound());
        mvc.perform(post("/engagements/{id}/reopen", id).with(as("sarra"))).andExpect(status().isNotFound());
        mvc.perform(delete("/engagements/{id}", id).with(as("sarra"))).andExpect(status().isNotFound());

        mvc.perform(get("/engagements/{id}", id))
                .andExpect(jsonPath("$.title").value("Submit the report"))
                .andExpect(jsonPath("$.status").value("OPEN"));
    }

    @Test
    void neverReplacesTheEngagementOfAnotherUserWithTheSameId() throws Exception {
        String id = create("Submit the report", "2026-12-31T22:59:00Z");

        mvc.perform(post("/engagements").with(as("sarra")).contentType(MediaType.APPLICATION_JSON).content("""
                        {"id": "%s", "title": "Stolen", "dueAt": "2026-12-31T22:59:00Z", "priority": "LOW"}
                        """.formatted(id)))
                .andExpect(status().isConflict());

        mvc.perform(get("/engagements/{id}", id)).andExpect(jsonPath("$.title").value("Submit the report"));
    }

    @Test
    void refusesARequestWithoutToken() throws Exception {
        mvc.perform(get("/engagements").with(anonymous())).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/health").with(anonymous())).andExpect(status().isOk());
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
