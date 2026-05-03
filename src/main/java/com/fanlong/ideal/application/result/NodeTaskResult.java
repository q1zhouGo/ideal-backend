package com.fanlong.ideal.application.result;

import com.fanlong.ideal.domain.enums.IdeaNodeTaskStatus;

public record NodeTaskResult(
        String title,
        String description,
        IdeaNodeTaskStatus status
) {
}
