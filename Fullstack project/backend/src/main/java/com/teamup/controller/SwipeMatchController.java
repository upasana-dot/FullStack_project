package com.teamup.controller;

import com.teamup.auth.security.AuthPrincipal;
import com.teamup.dto.SwipeMatchChatDtos.*;
import com.teamup.service.ChatService;
import com.teamup.service.SwipeMatchService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class SwipeMatchController {

    private final SwipeMatchService swipeMatchService;
    private final ChatService chatService;

    public SwipeMatchController(SwipeMatchService swipeMatchService, ChatService chatService) {
        this.swipeMatchService = swipeMatchService;
        this.chatService = chatService;
    }

    @PostMapping("/swipes")
    @ResponseStatus(HttpStatus.CREATED)
    public SwipeResponse recordSwipe(
        @AuthenticationPrincipal AuthPrincipal principal,
        @Valid @RequestBody SwipeRequest request
    ) {
        return swipeMatchService.recordSwipe(principal.getUserId(), request);
    }

    @GetMapping("/matches")
    public List<MatchDto> listMyMatches(@AuthenticationPrincipal AuthPrincipal principal) {
        return swipeMatchService.getMyMatches(principal.getUserId());
    }

    @GetMapping("/matches/{id}/messages")
    public List<ChatMessageDto> getMessages(
        @PathVariable Long id,
        @AuthenticationPrincipal AuthPrincipal principal
    ) {
        return chatService.getMessages(id, principal.getUserId());
    }

    @PostMapping("/matches/{id}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public ChatMessageDto postMessage(
        @PathVariable Long id,
        @AuthenticationPrincipal AuthPrincipal principal,
        @Valid @RequestBody ChatMessageRequest request
    ) {
        return chatService.sendMessage(id, principal.getUserId(), request.content());
    }
}

