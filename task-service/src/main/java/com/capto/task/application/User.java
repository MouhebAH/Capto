package com.capto.task.application;

/** The signed-in user. The email is given to reminder-service. */
public record User(String id, String email) {
}
