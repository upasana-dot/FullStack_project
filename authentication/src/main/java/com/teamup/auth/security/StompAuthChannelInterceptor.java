package com.teamup.auth.security;

import com.teamup.auth.model.UserAccount;
import com.teamup.auth.repository.UserAccountRepository;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * Authenticates WebSocket STOMP CONNECT frames using Bearer JWT headers.
 */
@Component
public class StompAuthChannelInterceptor implements ChannelInterceptor {

    private final JwtService jwtService;
    private final UserAccountRepository userAccountRepository;

    public StompAuthChannelInterceptor(JwtService jwtService, UserAccountRepository userAccountRepository) {
        this.jwtService = jwtService;
        this.userAccountRepository = userAccountRepository;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor != null && StompCommand.CONNECT.equals(accessor.getCommand())) {
            String authHeader = accessor.getFirstNativeHeader("Authorization");
            if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                throw new IllegalArgumentException("Missing Authorization Bearer token in STOMP CONNECT");
            }
            String token = authHeader.substring(7).trim();
            AuthPrincipal parsed = jwtService.parseAndValidate(token);
            UserAccount account = userAccountRepository.findById(parsed.getUserId())
                .orElseThrow(() -> new IllegalArgumentException("User account not found"));
            if (!account.isEnabled() || account.isSuspended()) {
                throw new IllegalArgumentException("User account is disabled or suspended");
            }
            AuthPrincipal livePrincipal = new AuthPrincipal(account.getId(), account.getEmail(), account.getRole());
            accessor.setUser(new UsernamePasswordAuthenticationToken(
                livePrincipal,
                null,
                livePrincipal.getAuthorities()
            ));
        }
        return message;
    }
}

