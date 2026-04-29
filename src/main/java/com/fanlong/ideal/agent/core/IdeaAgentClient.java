package com.fanlong.ideal.agent.core;

public interface IdeaAgentClient {

    IdeaAgentResult createIdea(CreateIdeaAgentRequest request);

    IdeaAgentResult updateIdea(UpdateIdeaAgentRequest request);
}
