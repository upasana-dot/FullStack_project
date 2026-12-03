package com.teamup;

import static org.junit.jupiter.api.Assertions.*;

import com.teamup.auth.dto.AuthResponse;
import com.teamup.auth.dto.LoginRequest;
import com.teamup.auth.dto.RegisterRequest;
import com.teamup.auth.model.Role;
import com.teamup.auth.model.UserAccount;
import com.teamup.auth.repository.UserAccountRepository;
import com.teamup.domain.Event;
import com.teamup.domain.Swipe;
import com.teamup.domain.UserReport;
import com.teamup.dto.ProfileAndEventDtos.*;
import com.teamup.dto.SwipeMatchChatDtos.*;
import com.teamup.dto.TeamAndSafetyDtos.*;
import com.teamup.repository.EventRepository;
import com.teamup.repository.MatchRepository;
import java.lang.reflect.Type;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class MutualMatchAndChatIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private UserAccountRepository userRepository;

    @Autowired
    private MatchRepository matchRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    @Test
    void candidateRankingMutualMatchWebSocketChatAndSafetyControls() throws Exception {
        UserAccount admin = userRepository.save(new UserAccount(
            "match-admin@teamup.dev", passwordEncoder.encode("Password123!"), Role.ADMIN
        ));
        String adminToken = login("match-admin@teamup.dev", "Password123!").token();

        Event event = eventRepository.save(new Event(
            "Match & Chat Hack", "Full-stack matching test", "AI", "Hybrid",
            LocalDate.now(), LocalDate.now().plusDays(1), 4, admin.getId()
        ));

        AuthResponse backendUser = register("be-user@teamup.dev", "Backend Dev", "BACKEND");
        AuthResponse frontendUser = register("fe-user@teamup.dev", "Frontend Dev", "FRONTEND");
        AuthResponse sameRoleUser = register("be2-user@teamup.dev", "Backend Peer", "BACKEND");

        // Update profiles with complementary skills
        putAuth("/api/profiles/me", backendUser.token(), new UpdateProfileRequest(
            "Backend Dev", "Spring Boot APIs", "Java & Postgres", "BACKEND", 8, "UTC+5:30",
            "INTERMEDIATE", "HYBRID", null, null, Set.of("Java", "Spring Boot", "PostgreSQL")
        ), ProfileDto.class);

        putAuth("/api/profiles/me", frontendUser.token(), new UpdateProfileRequest(
            "Frontend Dev", "React & Motion UI", "TypeScript & Figma", "FRONTEND", 8, "UTC+5:30",
            "INTERMEDIATE", "HYBRID", null, null, Set.of("React", "TypeScript", "Figma")
        ), ProfileDto.class);

        putAuth("/api/profiles/me", sameRoleUser.token(), new UpdateProfileRequest(
            "Backend Peer", "Java Dev", "Also Java", "BACKEND", 4, "UTC-5",
            "BEGINNER", "REMOTE", null, null, Set.of("Java", "Spring Boot")
        ), ProfileDto.class);

        // Join event
        postAuth("/api/events/" + event.getId() + "/join", backendUser.token(), null, EventDto.class);
        postAuth("/api/events/" + event.getId() + "/join", frontendUser.token(), null, EventDto.class);
        postAuth("/api/events/" + event.getId() + "/join", sameRoleUser.token(), null, EventDto.class);

        // Ranked candidates should rank complementary frontendUser above sameRoleUser with explanation
        ResponseEntity<List<CandidateDto>> candidatesRes = rest.exchange(
            "/api/events/" + event.getId() + "/candidates",
            HttpMethod.GET,
            new HttpEntity<>(bearer(backendUser.token())),
            new ParameterizedTypeReference<>() {}
        );
        assertEquals(HttpStatus.OK, candidatesRes.getStatusCode());
        List<CandidateDto> candidates = candidatesRes.getBody();
        assertNotNull(candidates);
        assertEquals(2, candidates.size());
        assertEquals(frontendUser.user().id(), candidates.get(0).userId());
        assertTrue(candidates.get(0).matchScore() > candidates.get(1).matchScore());
        assertTrue(candidates.get(0).explanation().contains("FRONTEND"));
        assertFalse(candidates.get(0).breakdown().complementarySkills().isEmpty());

        // Mutual swipe creates EXACTLY ONE match
        SwipeResponse swipe1 = postAuth("/api/swipes", backendUser.token(),
            new SwipeRequest(event.getId(), frontendUser.user().id(), Swipe.Direction.LIKE), SwipeResponse.class).getBody();
        assertNotNull(swipe1);
        assertFalse(swipe1.mutualMatch());
        assertNull(swipe1.matchId());

        SwipeResponse swipe2 = postAuth("/api/swipes", frontendUser.token(),
            new SwipeRequest(event.getId(), backendUser.user().id(), Swipe.Direction.LIKE), SwipeResponse.class).getBody();
        assertNotNull(swipe2);
        assertTrue(swipe2.mutualMatch());
        assertNotNull(swipe2.matchId());

        // Repeating the same swipe is idempotent and keeps exactly 1 match
        SwipeResponse swipe2Repeat = postAuth("/api/swipes", frontendUser.token(),
            new SwipeRequest(event.getId(), backendUser.user().id(), Swipe.Direction.LIKE), SwipeResponse.class).getBody();
        assertEquals(swipe2.matchId(), swipe2Repeat.matchId());
        assertEquals(1, matchRepository.findActiveMatchesForUser(backendUser.user().id()).stream()
            .filter(m -> m.getEventId().equals(event.getId())).count());

        // Real-time WebSocket STOMP chat over /ws -> /app/matches/{id}/chat
        WebSocketStompClient stompClient = new WebSocketStompClient(new StandardWebSocketClient());
        MappingJackson2MessageConverter converter = new MappingJackson2MessageConverter();
        converter.setObjectMapper(objectMapper);
        stompClient.setMessageConverter(converter);

        StompHeaders connectHeaders = new StompHeaders();
        connectHeaders.add("Authorization", "Bearer " + frontendUser.token());

        CompletableFuture<ChatMessageDto> receivedMsg = new CompletableFuture<>();
        StompSession session = stompClient.connectAsync(
            "ws://localhost:" + port + "/ws",
            new WebSocketHttpHeaders(),
            connectHeaders,
            new StompSessionHandlerAdapter() {
                @Override
                public void handleException(StompSession s, StompCommand cmd, StompHeaders h, byte[] payload, Throwable ex) {
                    receivedMsg.completeExceptionally(ex);
                }

                @Override
                public void handleTransportError(StompSession s, Throwable ex) {
                    receivedMsg.completeExceptionally(ex);
                }
            }
        ).get(5, TimeUnit.SECONDS);

        session.subscribe("/topic/matches/" + swipe2.matchId(), new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return ChatMessageDto.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                receivedMsg.complete((ChatMessageDto) payload);
            }
        });

        // Give broker subscription a moment to register
        Thread.sleep(200);
        session.send("/app/matches/" + swipe2.matchId() + "/chat", new ChatMessageRequest("Hello via STOMP!"));

        ChatMessageDto wsDto = receivedMsg.get(5, TimeUnit.SECONDS);
        assertEquals("Hello via STOMP!", wsDto.content());
        assertEquals(frontendUser.user().id(), wsDto.senderId());
        session.disconnect();

        // Verify REST message history also persisted it
        ResponseEntity<List<ChatMessageDto>> history = rest.exchange(
            "/api/matches/" + swipe2.matchId() + "/messages",
            HttpMethod.GET,
            new HttpEntity<>(bearer(backendUser.token())),
            new ParameterizedTypeReference<>() {}
        );
        assertEquals(1, history.getBody().size());
        assertEquals("Hello via STOMP!", history.getBody().get(0).content());

        // Report + Block controls
        ReportDto report = postAuth("/api/safety/reports", backendUser.token(),
            new ReportUserRequest(frontendUser.user().id(), swipe2.matchId(), "SPAM", "Test report"),
            ReportDto.class).getBody();
        assertNotNull(report);
        assertEquals(UserReport.Status.OPEN, report.status());

        postAuth("/api/safety/blocks", backendUser.token(),
            new BlockUserRequest(frontendUser.user().id(), "Testing block"),
            BlockDto.class);

        // Messaging is now blocked (403 Forbidden)
        ResponseEntity<String> blockedMsgAttempt = postAuth("/api/matches/" + swipe2.matchId() + "/messages",
            frontendUser.token(), new ChatMessageRequest("Blocked?"), String.class);
        assertEquals(HttpStatus.FORBIDDEN, blockedMsgAttempt.getStatusCode());

        // Admin can resolve the report
        ResponseEntity<ReportDto> resolved = rest.exchange(
            "/api/admin/reports/" + report.id(),
            HttpMethod.PATCH,
            new HttpEntity<>(new ResolveReportRequest(UserReport.Status.RESOLVED, "Reviewed", false), bearer(adminToken)),
            ReportDto.class
        );
        assertEquals(HttpStatus.OK, resolved.getStatusCode());
        assertEquals(UserReport.Status.RESOLVED, resolved.getBody().status());
    }

    private AuthResponse register(String email, String name, String primaryRole) {
        return rest.postForEntity(
            "/api/auth/register",
            new RegisterRequest(email, "Password123!", name, primaryRole, "PARTICIPANT"),
            AuthResponse.class
        ).getBody();
    }

    private AuthResponse login(String email, String password) {
        return rest.postForEntity("/api/auth/login", new LoginRequest(email, password), AuthResponse.class).getBody();
    }

    private static HttpHeaders bearer(String token) {
        HttpHeaders h = new HttpHeaders();
        h.setBearerAuth(token);
        h.setContentType(MediaType.APPLICATION_JSON);
        return h;
    }

    private <T> ResponseEntity<T> postAuth(String url, String token, Object body, Class<T> type) {
        return rest.exchange(url, HttpMethod.POST, new HttpEntity<>(body, bearer(token)), type);
    }

    private <T> ResponseEntity<T> putAuth(String url, String token, Object body, Class<T> type) {
        return rest.exchange(url, HttpMethod.PUT, new HttpEntity<>(body, bearer(token)), type);
    }
}

