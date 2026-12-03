package com.teamup.controller;

import com.teamup.auth.security.AuthPrincipal;
import com.teamup.dto.SwipeMatchChatDtos.ChatMessageDto;
import com.teamup.dto.SwipeMatchChatDtos.ChatMessageRequest;
import com.teamup.service.ChatService;
import java.security.Principal;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;

/**
 * STOMP WebSocket controller listening at /app/matches/{id}/chat.
 */
@Controller
public class ChatWebSocketController {

    private final ChatService chatService;

    public ChatWebSocketController(ChatService chatService) {
        this.chatService = chatService;
    }

    @MessageMapping("/matches/{id}/chat")
    public ChatMessageDto handleChatMessage(
        @DestinationVariable Long id,
        @Payload ChatMessageRequest request,
        Principal principal
    ) {
        AuthPrincipal user = extractPrincipal(principal);
        if (user == null) {
            throw new IllegalArgumentException("Unauthenticated WebSocket session");
        }
        return chatService.sendMessage(id, user.getUserId(), request.content());
    }

    private static AuthPrincipal extractPrincipal(Principal principal) {
        if (principal instanceof Authentication auth && auth.getPrincipal() instanceof AuthPrincipal ap) {
            return ap;
        }
        if (principal instanceof AuthPrincipal ap) {
            return ap;
        }
        return null;
    }
}

