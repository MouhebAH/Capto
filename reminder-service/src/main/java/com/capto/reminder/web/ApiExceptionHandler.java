package com.capto.reminder.web;

import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Returns every error as an RFC 9457 problem. */
@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {
}
