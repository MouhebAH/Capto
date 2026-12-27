package com.capto.capture.application;

public class TaskServiceException extends RuntimeException {

    public TaskServiceException(Throwable cause) {
        super("task-service did not answer correctly", cause);
    }
}
