package com.lidekai.day07backend.controller;

import com.lidekai.day07backend.common.Result;
import com.lidekai.day07backend.exception.BusinessException;
import com.lidekai.day07backend.service.ChatService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    public record ChatRequest(String text, String model) {
    }

    @GetMapping("/models")
    public Result<List<ChatService.ModelOption>> models() {
        return Result.ok(chatService.models());
    }

    @PostMapping("/stream")
    public void stream(@RequestBody ChatRequest request, HttpSession session, HttpServletResponse response)
            throws IOException {
        if (request == null || request.text() == null || request.text().isBlank()) {
            throw new BusinessException(400, "问题不能为空");
        }
        String model = request.model() == null ? null : request.model().trim();
        if (model != null && !model.isEmpty() && !chatService.isSupportedModel(model)) {
            throw new BusinessException(400, "不支持的模型");
        }
        chatService.stream(request.text().trim(), model, session, response);
    }

    @PostMapping("/clear")
    public Result<Void> clear(HttpSession session) {
        chatService.clear(session);
        return Result.ok(null);
    }
}
