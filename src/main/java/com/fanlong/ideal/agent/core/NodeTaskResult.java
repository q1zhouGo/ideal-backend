package com.fanlong.ideal.agent.core;

import com.fanlong.ideal.node.IdeaNodeTaskStatus;

public record NodeTaskResult(
        String title,
        String description,
        IdeaNodeTaskStatus status
) {
}
