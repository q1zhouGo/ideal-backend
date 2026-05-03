package com.fanlong.ideal.application.command;

public record CreateIdeaAgentRequest(
        Long ideaId,
        String userId,
        String rawInput
) {
}
