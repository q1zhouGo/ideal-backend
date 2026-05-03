package com.fanlong.ideal.infrastructure.llm.client;

import com.fanlong.ideal.application.command.CreateIdeaAgentRequest;
import com.fanlong.ideal.application.command.UpdateIdeaAgentRequest;
import com.fanlong.ideal.application.result.IdeaAgentResult;

public interface IdeaAgentClient {

    IdeaAgentResult createIdea(CreateIdeaAgentRequest request);

    IdeaAgentResult updateIdea(UpdateIdeaAgentRequest request);
}
