package com.fanlong.ideal.agent;

public record CreateIdeaAgentRequest(
        String userId,
        String rawInput
) {
}
