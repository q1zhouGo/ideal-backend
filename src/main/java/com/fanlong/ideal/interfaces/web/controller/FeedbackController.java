package com.fanlong.ideal.interfaces.web.controller;

import com.fanlong.ideal.application.service.FeedbackService;
import com.fanlong.ideal.common.response.ApiResponse;
import com.fanlong.ideal.interfaces.web.request.CreateFeedbackRequest;
import com.fanlong.ideal.interfaces.web.response.FeedbackResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ideas/{ideaId}/feedbacks")
public class FeedbackController {

    private final FeedbackService feedbackService;

    public FeedbackController(FeedbackService feedbackService) {
        this.feedbackService = feedbackService;
    }

    @PostMapping
    public ApiResponse<FeedbackResponse> createFeedback(
            @PathVariable Long ideaId,
            @Valid @RequestBody CreateFeedbackRequest request
    ) {
        return ApiResponse.success(feedbackService.createFeedback(ideaId, request));
    }
}
