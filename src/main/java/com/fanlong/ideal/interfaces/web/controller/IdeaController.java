package com.fanlong.ideal.interfaces.web.controller;

import com.fanlong.ideal.application.service.IdeaService;
import com.fanlong.ideal.common.response.ApiResponse;
import com.fanlong.ideal.interfaces.web.request.CreateIdeaRequest;
import com.fanlong.ideal.interfaces.web.response.IdeaListItemResponse;
import com.fanlong.ideal.interfaces.web.response.IdeaResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/ideas")
public class IdeaController {

    private final IdeaService ideaService;

    public IdeaController(IdeaService ideaService) {
        this.ideaService = ideaService;
    }

    @PostMapping
    public ApiResponse<IdeaResponse> createIdea(@Valid @RequestBody CreateIdeaRequest request) {
        return ApiResponse.success(ideaService.createIdea(request));
    }

    @GetMapping
    public ApiResponse<List<IdeaListItemResponse>> listIdeas(@RequestParam("user_id") @NotBlank String userId) {
        return ApiResponse.success(ideaService.listIdeas(userId));
    }

    @GetMapping("/{id}")
    public ApiResponse<IdeaResponse> getIdea(@PathVariable Long id) {
        return ApiResponse.success(ideaService.getIdea(id));
    }
}
