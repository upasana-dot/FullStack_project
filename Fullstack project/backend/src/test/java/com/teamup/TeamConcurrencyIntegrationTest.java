package com.teamup;

import static org.junit.jupiter.api.Assertions.*;

import com.teamup.auth.dto.AuthResponse;
import com.teamup.auth.dto.LoginRequest;
import com.teamup.auth.dto.RegisterRequest;
import com.teamup.auth.model.Role;
import com.teamup.auth.model.UserAccount;
import com.teamup.auth.repository.UserAccountRepository;
import com.teamup.domain.Event;
import com.teamup.dto.TeamAndSafetyDtos.*;
import com.teamup.repository.EventRepository;
import com.teamup.repository.TeamRepository;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class TeamConcurrencyIntegrationTest {

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private UserAccountRepository userRepository;

    @Autowired
    private TeamRepository teamRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void concurrentInvitationsCannotOverfillTeamAndCaptainCanTransfer() throws Exception {
        UserAccount admin = userRepository.save(new UserAccount(
            "conc-admin@teamup.dev", passwordEncoder.encode("Password123!"), Role.ADMIN
        ));
        Event event = eventRepository.save(new Event(
            "Concurrency Hack", "Testing atomic team capacity", "Cloud", "Online",
            LocalDate.now(), LocalDate.now().plusDays(2), 3, admin.getId()
        ));

        AuthResponse captain = register("cap@teamup.dev", "Captain One", "BACKEND");
        AuthResponse memberA = register("mema@teamup.dev", "Member Alpha", "FRONTEND");
        AuthResponse raceUser1 = register("race1@teamup.dev", "Race User 1", "DESIGN");
        AuthResponse raceUser2 = register("race2@teamup.dev", "Race User 2", "ML_AI");

        // Captain creates team with maxSize = 3
        TeamDto createdTeam = postAuth(
            "/api/teams",
            captain.token(),
            new CreateTeamRequest(event.getId(), "AtomicSquad", "Max 3 builders", 3),
            TeamDto.class
        ).getBody();
        assertNotNull(createdTeam);
        assertEquals(1, createdTeam.currentSize());

        // Fill slot 2 of 3
        InvitationDto invA = postAuth(
            "/api/teams/" + createdTeam.id() + "/invitations",
            captain.token(),
            new CreateInvitationRequest(memberA.user().id(), "Join slot 2"),
            InvitationDto.class
        ).getBody();
        assertNotNull(invA);
        ResponseEntity<TeamDto> acceptA = postAuth(
            "/api/invitations/" + invA.id() + "/accept",
            memberA.token(),
            null,
            TeamDto.class
        );
        assertEquals(HttpStatus.OK, acceptA.getStatusCode());
        assertEquals(2, acceptA.getBody().currentSize());

        // Send two pending invitations competing for the single remaining slot (slot 3 of 3)
        InvitationDto inv1 = postAuth(
            "/api/teams/" + createdTeam.id() + "/invitations",
            captain.token(),
            new CreateInvitationRequest(raceUser1.user().id(), "Last slot race 1"),
            InvitationDto.class
        ).getBody();
        InvitationDto inv2 = postAuth(
            "/api/teams/" + createdTeam.id() + "/invitations",
            captain.token(),
            new CreateInvitationRequest(raceUser2.user().id(), "Last slot race 2"),
            InvitationDto.class
        ).getBody();
        assertNotNull(inv1);
        assertNotNull(inv2);

        // Fire both acceptances simultaneously
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        Callable<ResponseEntity<String>> task1 = () -> {
            ready.countDown();
            start.await();
            return postAuth("/api/invitations/" + inv1.id() + "/accept", raceUser1.token(), null, String.class);
        };
        Callable<ResponseEntity<String>> task2 = () -> {
            ready.countDown();
            start.await();
            return postAuth("/api/invitations/" + inv2.id() + "/accept", raceUser2.token(), null, String.class);
        };

        Future<ResponseEntity<String>> f1 = pool.submit(task1);
        Future<ResponseEntity<String>> f2 = pool.submit(task2);
        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();

        List<HttpStatusCode> statuses = new ArrayList<>();
        statuses.add(f1.get(10, TimeUnit.SECONDS).getStatusCode());
        statuses.add(f2.get(10, TimeUnit.SECONDS).getStatusCode());
        pool.shutdown();

        long okCount = statuses.stream().filter(s -> s == HttpStatus.OK).count();
        long conflictCount = statuses.stream().filter(s -> s == HttpStatus.CONFLICT).count();

        assertEquals(1, okCount, "Exactly one concurrent acceptance must succeed, got: " + statuses);
        assertEquals(1, conflictCount, "Exactly one concurrent acceptance must be rejected with 409 CONFLICT, got: " + statuses);

        TeamDto finalTeam = getAuth("/api/teams/" + createdTeam.id(), captain.token(), TeamDto.class).getBody();
        assertNotNull(finalTeam);
        assertEquals(3, finalTeam.currentSize());
        assertEquals(3, finalTeam.members().size());
        assertEquals(3, teamRepository.findById(createdTeam.id()).orElseThrow().getCurrentSize());

        // Verify Captain Transfer works and revokes old captain's invite privilege
        ResponseEntity<TeamDto> transferred = postAuth(
            "/api/teams/" + createdTeam.id() + "/transfer-captain",
            captain.token(),
            new TransferCaptainRequest(memberA.user().id()),
            TeamDto.class
        );
        assertEquals(HttpStatus.OK, transferred.getStatusCode());
        assertEquals(memberA.user().id(), transferred.getBody().captainId());

        // Old captain can no longer invite
        AuthResponse extra = register("extra@teamup.dev", "Extra User", "DEVOPS");
        ResponseEntity<String> oldCapInvite = postAuth(
            "/api/teams/" + createdTeam.id() + "/invitations",
            captain.token(),
            new CreateInvitationRequest(extra.user().id(), "Should fail"),
            String.class
        );
        assertEquals(HttpStatus.FORBIDDEN, oldCapInvite.getStatusCode());
    }

    private AuthResponse register(String email, String name, String primaryRole) {
        ResponseEntity<AuthResponse> res = rest.postForEntity(
            "/api/auth/register",
            new RegisterRequest(email, "Password123!", name, primaryRole, "PARTICIPANT"),
            AuthResponse.class
        );
        assertEquals(HttpStatus.CREATED, res.getStatusCode());
        return res.getBody();
    }

    private <T> ResponseEntity<T> postAuth(String url, String token, Object body, Class<T> responseType) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return rest.exchange(url, HttpMethod.POST, new HttpEntity<>(body, headers), responseType);
    }

    private <T> ResponseEntity<T> getAuth(String url, String token, Class<T> responseType) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return rest.exchange(url, HttpMethod.GET, new HttpEntity<>(headers), responseType);
    }
}

