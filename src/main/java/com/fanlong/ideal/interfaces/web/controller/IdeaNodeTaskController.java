package com.fanlong.ideal.interfaces.web.controller;

import com.fanlong.ideal.application.service.IdeaNodeTaskService;
import com.fanlong.ideal.common.response.ApiResponse;
import com.fanlong.ideal.interfaces.web.response.TaskCompleteResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ideas/{ideaId}/tasks")
public class IdeaNodeTaskController {

    private final IdeaNodeTaskService ideaNodeTaskService;

    public IdeaNodeTaskController(IdeaNodeTaskService ideaNodeTaskService) {
        this.ideaNodeTaskService = ideaNodeTaskService;
    }

    @PostMapping("/{taskId}/complete")
    public ApiResponse<TaskCompleteResponse> completeTask(
            @PathVariable Long ideaId,
            @PathVariable Long taskId
    ) {
        return ApiResponse.success(ideaNodeTaskService.completeTask(ideaId, taskId));
    }
}
