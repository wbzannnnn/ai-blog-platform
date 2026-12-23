package com.aiblog.controller;

import com.aiblog.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import com.aiblog.entity.Users;
import com.aiblog.enums.Status;
import com.aiblog.mapper.PostsMapper;
import com.aiblog.service.impl.SearchAgentService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

import java.util.Map;

@RestController
@RequestMapping("/ai")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AiChatController {
    private final PostsMapper posts;
    private final SearchAgentService search;

    @PostMapping("/chat")
    public Map<String, Object> chat(@RequestBody Map<String, String> request,
            @AuthenticationPrincipal Users user) {
        String question = request.getOrDefault("message", "");
        if (question == null || question.isBlank() || question.length() > 1000)
            throw new BusinessException(400, "请输入 1 至 1000 字的问题");
        String conversation = request.getOrDefault("conversationId", "default");
        if (conversation == null || !conversation.matches("[a-zA-Z0-9_-]{1,100}"))
            throw new BusinessException(400, "对话编号无效");
        String answer;
        if (question.contains("待审核")) {
            var queue = posts.page(null, Status.PENDING_REVIEW, null, 0, 5);
            answer = "待审核共 " + posts.countByStatus(Status.PENDING_REVIEW) + " 篇。"
                    + queue.stream().map(p -> "\n- " + p.getTitle()).collect(java.util.stream.Collectors.joining());
        } else if (question.matches(".*(删除|通过审核|修改|禁用|启用|拒绝|批准).*")) {
            answer = "助手仅提供查询，请在相应管理页面核对并操作。";
        } else {
            answer = search.chat("admin:" + user.getId() + ":" + conversation, question).answer();
        }
        return Map.of("code", 200, "message", "success", "data",
                Map.of("response", answer, "timestamp", System.currentTimeMillis()));
    }

    @GetMapping("/capabilities")
    public Map<String, Object> getCapabilities() {
        return Map.of("code", 200, "message", "success", "data", Map.of(
                "name", "管理助手", "description", "查询已发布文章和待审核队列",
                "exampleQuestions", java.util.List.of("有哪些待审核文章？", "目前有多少篇已发布文章？", "最近发布的文章分别讲了什么？")));
    }
}
