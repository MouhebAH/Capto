package com.capto.task.web;

import com.capto.task.SignedInUser;
import com.capto.task.application.EngagementNotFoundException;
import com.capto.task.application.EngagementService;
import com.capto.task.domain.EngagementCompletedException;
import com.capto.task.infrastructure.SecurityConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static com.capto.task.SignedInUser.MOUHEB;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = EngagementController.class, properties = {
        "spring.cloud.config.enabled=false",
        "CONFIG_SOURCE=file:../config-service/src/main/resources/configurations/",
        "eureka.client.enabled=false"})
@Import({SecurityConfiguration.class, SignedInUser.class})
class EngagementControllerTest {

    private static final UUID ID = UUID.randomUUID();
    private static final String VALID_BODY = """
            {"title": "Submit the report", "dueAt": "2026-12-31T23:59:00+01:00", "priority": "HIGH"}
            """;

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private EngagementService service;

    @Test
    void namesEachInvalidField() throws Exception {
        mvc.perform(post("/engagements").contentType(MediaType.APPLICATION_JSON).content("{\"title\": \" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").exists())
                .andExpect(jsonPath("$.errors.dueAt").exists())
                .andExpect(jsonPath("$.errors.priority").exists());
        verifyNoInteractions(service);
    }

    @Test
    void rejectsInvalidParametersAndUnreadableBodies() throws Exception {
        mvc.perform(get("/engagements").param("size", "101")).andExpect(status().isBadRequest());
        mvc.perform(get("/engagements").param("status", "UNKNOWN")).andExpect(status().isBadRequest());
        mvc.perform(get("/engagements/not-a-uuid")).andExpect(status().isBadRequest());
        mvc.perform(post("/engagements").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"x\", \"dueAt\": \"tomorrow\", \"priority\": \"HIGH\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void returnsNotFoundForAnUnknownEngagement() throws Exception {
        given(service.get(MOUHEB, ID)).willThrow(new EngagementNotFoundException(ID));

        mvc.perform(get("/engagements/{id}", ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Engagement " + ID + " not found"));
    }

    @Test
    void returnsConflictWhenTheEngagementCannotBeEdited() throws Exception {
        given(service.edit(any(), any(), any(), any(), any()))
                .willThrow(new EngagementCompletedException(ID))
                .willThrow(new OptimisticLockingFailureException("stale version"));

        for (int attempt = 0; attempt < 2; attempt++) {
            mvc.perform(put("/engagements/{id}", ID).contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                    .andExpect(status().isConflict());
        }
    }
}
