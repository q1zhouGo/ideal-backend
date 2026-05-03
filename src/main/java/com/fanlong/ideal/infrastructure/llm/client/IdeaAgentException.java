package com.fanlong.ideal.infrastructure.llm.client;

public class IdeaAgentException extends RuntimeException {

    public IdeaAgentException(String message) {
        super(message);
    }

    public IdeaAgentException(String message, Throwable cause) {
        super(message, cause);
    }
}
