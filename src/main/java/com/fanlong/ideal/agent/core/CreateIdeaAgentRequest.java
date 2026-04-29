package com.fanlong.ideal.agent.core;

public record CreateIdeaAgentRequest(
        Long ideaId,
        String userId,
        String rawInput
) {
}
