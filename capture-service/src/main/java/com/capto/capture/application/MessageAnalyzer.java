package com.capto.capture.application;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

public interface MessageAnalyzer {

    /**
     * @param now used to understand relative dates such as "next Friday"
     * @throws AnalysisException when the AI model gives no usable answer
     */
    List<ExtractedTask> analyze(String text, Instant now, ZoneId timeZone);
}
