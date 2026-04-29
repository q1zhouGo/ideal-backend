package com.fanlong.ideal.agent;

public record UpdateIdeaAgentRequest(
        Long ideaId,
        String userId,
        String rawInput
) {
}
