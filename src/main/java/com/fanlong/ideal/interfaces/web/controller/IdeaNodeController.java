package com.fanlong.ideal.interfaces.web.controller;

import com.fanlong.ideal.application.service.IdeaNodeTaskService;
import com.fanlong.ideal.common.response.ApiResponse;
import com.fanlong.ideal.interfaces.web.response.FeedbackResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ideas/{ideaId}/nodes")
public class IdeaNodeController {

    private final IdeaNodeTaskService ideaNodeTaskService;

    public IdeaNodeController(IdeaNodeTaskService ideaNodeTaskService) {
        this.ideaNodeTaskService = ideaNodeTaskService;
    }

    @PostMapping("/{nodeId}/next")
    public ApiResponse<FeedbackResponse> requestNextNode(
            @PathVariable Long ideaId,
            @PathVariable Long nodeId
    ) {
        return ApiResponse.success(ideaNodeTaskService.requestNextNode(ideaId, nodeId));
    }
}
