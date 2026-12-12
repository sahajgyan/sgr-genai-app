package com.sgr.ai.common.state;

/** Tokens used by all AI calls of one job. The model is the one of the last call. */
public record TokenUsage(String model, int calls, int inputTokens, int outputTokens, int totalTokens) {

    public static final TokenUsage NONE = new TokenUsage(null, 0, 0, 0, 0);

    public TokenUsage plus(String model, Integer input, Integer output, Integer total) {
        return new TokenUsage(model, calls + 1, inputTokens + zero(input), outputTokens + zero(output), totalTokens + zero(total));
    }

    private static int zero(Integer value) {
        return value == null ? 0 : value;
    }
}
