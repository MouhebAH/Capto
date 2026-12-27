package com.capto.capture.web;

import com.capto.capture.domain.CaptureSource;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.ZoneId;

public record CaptureRequest(
        @NotBlank @Size(max = 10_000) String text,
        @NotNull CaptureSource source,
        ZoneId timeZone) {
}
