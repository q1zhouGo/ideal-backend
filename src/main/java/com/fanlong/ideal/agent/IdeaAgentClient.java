package com.fanlong.ideal.agent;

public interface IdeaAgentClient {

    IdeaAgentResult createIdea(CreateIdeaAgentRequest request);

    IdeaAgentResult updateIdea(UpdateIdeaAgentRequest request);
}
