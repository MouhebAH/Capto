package com.capto.capture.infrastructure.task;

import com.capto.capture.application.EngagementGateway;
import com.capto.capture.application.PageResult;
import com.capto.capture.application.TaskServiceException;
import com.capto.capture.domain.ExistingEngagement;
import com.capto.capture.domain.Priority;
import feign.FeignException;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Component
class FeignEngagementGateway implements EngagementGateway {

    private static final int PAGE_SIZE = 100;

    private final TaskClient client;

    FeignEngagementGateway(TaskClient client) {
        this.client = client;
    }

    @Override
    public List<ExistingEngagement> findOpen() {
        try {
            List<ExistingEngagement> open = new ArrayList<>();
            PageResult<ExistingEngagement> result;
            int page = 0;
            do {
                result = client.list("OPEN", page++, PAGE_SIZE);
                open.addAll(result.items());
            } while ((long) page * PAGE_SIZE < result.total());
            return open;
        } catch (FeignException exception) {
            throw new TaskServiceException(exception);
        }
    }

    @Override
    public void create(UUID id, String title, Instant dueAt, Priority priority) {
        try {
            client.create(new TaskClient.NewEngagement(id, title, dueAt, priority));
        } catch (FeignException exception) {
            throw new TaskServiceException(exception);
        }
    }
}
