package com.sgr.ai.common.state;

import com.fasterxml.jackson.annotation.JsonInclude;

public record JobStatusResponse(
        String jobId,
        String status,
        String result,
        @JsonInclude(JsonInclude.Include.NON_NULL) TokenUsage usage) {

    public JobStatusResponse(String jobId, String status, String result) {
        this(jobId, status, result, null);
    }
}
