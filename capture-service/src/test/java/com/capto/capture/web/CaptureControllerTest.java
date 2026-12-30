package com.capto.capture.web;

import com.capto.capture.SignedInUser;
import com.capto.capture.application.CaptureService;
import com.capto.capture.application.TaskServiceException;
import com.capto.capture.domain.Capture;
import com.capto.capture.domain.CaptureSource;
import com.capto.capture.infrastructure.SecurityConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;

import static com.capto.capture.SignedInUser.MOUHEB;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = CaptureController.class, properties = {
        "spring.cloud.config.enabled=false",
        "CONFIG_SOURCE=file:../config-service/src/main/resources/configurations/",
        "eureka.client.enabled=false"})
@Import({SecurityConfiguration.class, SignedInUser.class})
class CaptureControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private CaptureService service;

    @Test
    void readsDatesInTunisWhenNoTimeZoneIsSent() throws Exception {
        ZoneId tunis = ZoneId.of("Africa/Tunis");
        given(service.submit(MOUHEB, "Report due tomorrow", CaptureSource.CHAT, tunis))
                .willReturn(
                        Capture.submit(MOUHEB, "Report due tomorrow", CaptureSource.CHAT, tunis, Instant.EPOCH));

        submit("{\"text\": \"Report due tomorrow\", \"source\": \"CHAT\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.timeZone").value("Africa/Tunis"))
                .andExpect(jsonPath("$.suggestions").isEmpty());
    }

    @Test
    void rejectsInvalidMessages() throws Exception {
        submit("{\"text\": \" \"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.text").exists())
                .andExpect(jsonPath("$.errors.source").exists());
        submit("{\"text\": \"" + "a".repeat(10_001) + "\", \"source\": \"CHAT\"}")
                .andExpect(status().isBadRequest());
        submit("{\"text\": \"Report due tomorrow\", \"source\": \"CHAT\", \"timeZone\": \"Mars/Base\"}")
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void asksToTryAgainWhenTaskServiceIsDown() throws Exception {
        given(service.accept(any(), any(), any(), any(), any(), any())).willThrow(new TaskServiceException(null));

        mvc.perform(post("/captures/{id}/suggestions/{suggestionId}/accept", UUID.randomUUID(), UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"Report\", \"dueAt\": \"2026-12-31T22:59:00Z\", \"priority\": \"HIGH\"}"))
                .andExpect(status().isServiceUnavailable());
    }

    private ResultActions submit(String body) throws Exception {
        return mvc.perform(post("/captures").contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
