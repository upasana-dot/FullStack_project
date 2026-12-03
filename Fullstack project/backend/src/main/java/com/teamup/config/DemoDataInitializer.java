package com.teamup.config;

import com.teamup.auth.model.Role;
import com.teamup.auth.model.UserAccount;
import com.teamup.auth.repository.UserAccountRepository;
import com.teamup.domain.*;
import com.teamup.repository.*;
import java.time.LocalDate;
import java.util.Set;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Populates demo accounts, hackathon events, matches, messages, and a 3/4-full team
 * when running under the zero-config H2 demo profile.
 */
@Component
@Profile("h2")
public class DemoDataInitializer implements CommandLineRunner {

    private final UserAccountRepository userRepository;
    private final ProfileRepository profileRepository;
    private final EventRepository eventRepository;
    private final EventParticipantRepository participantRepository;
    private final SwipeRepository swipeRepository;
    private final MatchRepository matchRepository;
    private final MessageRepository messageRepository;
    private final TeamRepository teamRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final InvitationRepository invitationRepository;
    private final PasswordEncoder passwordEncoder;

    public DemoDataInitializer(
        UserAccountRepository userRepository,
        ProfileRepository profileRepository,
        EventRepository eventRepository,
        EventParticipantRepository participantRepository,
        SwipeRepository swipeRepository,
        MatchRepository matchRepository,
        MessageRepository messageRepository,
        TeamRepository teamRepository,
        TeamMemberRepository teamMemberRepository,
        InvitationRepository invitationRepository,
        PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
        this.eventRepository = eventRepository;
        this.participantRepository = participantRepository;
        this.swipeRepository = swipeRepository;
        this.matchRepository = matchRepository;
        this.messageRepository = messageRepository;
        this.teamRepository = teamRepository;
        this.teamMemberRepository = teamMemberRepository;
        this.invitationRepository = invitationRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.count() > 0) {
            return;
        }

        String hash = passwordEncoder.encode("Password123!");
        UserAccount admin = userRepository.save(new UserAccount("admin@teamup.dev", hash, Role.ADMIN));
        UserAccount maya = userRepository.save(new UserAccount("maya@teamup.dev", hash, Role.CAPTAIN));
        UserAccount alex = userRepository.save(new UserAccount("alex@teamup.dev", hash, Role.PARTICIPANT));
        UserAccount priya = userRepository.save(new UserAccount("priya@teamup.dev", hash, Role.PARTICIPANT));
        UserAccount liam = userRepository.save(new UserAccount("liam@teamup.dev", hash, Role.PARTICIPANT));
        UserAccount sofia = userRepository.save(new UserAccount("sofia@teamup.dev", hash, Role.PARTICIPANT));
        UserAccount noah = userRepository.save(new UserAccount("noah@teamup.dev", hash, Role.PARTICIPANT));

        saveProfile(admin.getId(), "Avery Chen", "Hackathon Organizer & Admin", "Managing platform events, safety moderation, and team rules.", "PRODUCT", 8, "UTC+5:30", "ADVANCED", "HYBRID", Set.of("Product Strategy", "Moderation"));
        saveProfile(maya.getId(), "Maya Lin", "Distributed Systems & Spring Boot Captain", "Building resilient Java/Spring Boot APIs, PostgreSQL locking, and WebSocket services.", "BACKEND", 10, "UTC+5:30", "ADVANCED", "HYBRID", Set.of("Java", "Spring Boot", "PostgreSQL", "WebSocket", "Docker"));
        saveProfile(alex.getId(), "Alex Rivera", "React, TypeScript & Motion UI Engineer", "Crafting swipeable touch-first UIs, design systems, and live collaborative dashboards.", "FRONTEND", 10, "UTC+5:30", "INTERMEDIATE", "HYBRID", Set.of("React", "TypeScript", "CSS", "WebSocket", "Figma"));
        saveProfile(priya.getId(), "Priya Nair", "Applied AI & LLM Pipeline Builder", "FastAPI, PyTorch, RAG retrieval, and real-time inference optimization for hackathons.", "ML_AI", 8, "UTC+5:30", "ADVANCED", "REMOTE", Set.of("Python", "PyTorch", "FastAPI", "LLM", "PostgreSQL"));
        saveProfile(liam.getId(), "Liam O'Connor", "Cloud, Docker & Kubernetes Engineer", "Zero-downtime CI/CD, Postgres tuning, observability, and Terraform.", "DEVOPS", 9, "UTC+0", "INTERMEDIATE", "REMOTE", Set.of("Docker", "Kubernetes", "AWS", "PostgreSQL", "CI/CD"));
        saveProfile(sofia.getId(), "Sofia Martinez", "Product Designer & UX Researcher", "Figma prototyping, accessibility, user flows, and pitch deck storytelling.", "DESIGN", 7, "UTC+5:30", "INTERMEDIATE", "HYBRID", Set.of("Figma", "UI/UX", "Design Systems", "User Research", "Pitching"));
        saveProfile(noah.getId(), "Noah Kim", "Full-Stack Mobile & Flutter Developer", "Cross-platform mobile apps, WebSockets, and offline-first sync.", "MOBILE", 6, "UTC+9", "BEGINNER", "REMOTE", Set.of("Flutter", "Dart", "Firebase", "REST APIs"));

        Event civicHack = eventRepository.save(new Event(
            "Global AI & Civic Hack 2026",
            "48-hour sprint building human-centered AI tools and resilient community platforms.",
            "AI & Civic Tech",
            "Hybrid · Bengaluru & Online",
            LocalDate.of(2026, 12, 18),
            LocalDate.of(2026, 12, 20),
            4,
            admin.getId()
        ));
        Event fintechJam = eventRepository.save(new Event(
            "FinTech & Cloud Resilience Jam",
            "Build fault-tolerant payment, concurrency, and observability solutions in 36 hours.",
            "FinTech & Cloud",
            "Online Global",
            LocalDate.of(2027, 1, 15),
            LocalDate.of(2027, 1, 17),
            4,
            admin.getId()
        ));

        for (UserAccount u : java.util.List.of(maya, alex, priya, liam, sofia, noah)) {
            participantRepository.save(new EventParticipant(civicHack.getId(), u.getId()));
        }
        for (UserAccount u : java.util.List.of(maya, alex, liam)) {
            participantRepository.save(new EventParticipant(fintechJam.getId(), u.getId()));
        }

        swipeRepository.save(new Swipe(civicHack.getId(), maya.getId(), alex.getId(), Swipe.Direction.LIKE));
        swipeRepository.save(new Swipe(civicHack.getId(), alex.getId(), maya.getId(), Swipe.Direction.LIKE));
        swipeRepository.save(new Swipe(civicHack.getId(), priya.getId(), alex.getId(), Swipe.Direction.LIKE));

        Match match = matchRepository.save(new Match(civicHack.getId(), maya.getId(), alex.getId()));
        messageRepository.save(new Message(match.getId(), maya.getId(), "Hey Alex! Loved your React + WebSocket portfolio. Want to build an AI civic platform together?"));
        messageRepository.save(new Message(match.getId(), alex.getId(), "Definitely Maya! Your Spring Boot + Postgres concurrency background complements my frontend stack."));

        Team byteForce = teamRepository.save(new Team(
            civicHack.getId(),
            "ByteForce",
            "Full-stack AI civic resilience squad — 1 slot left!",
            maya.getId(),
            4
        ));
        teamMemberRepository.save(new TeamMember(byteForce.getId(), civicHack.getId(), maya.getId(), TeamMember.TeamRole.CAPTAIN));
        teamMemberRepository.save(new TeamMember(byteForce.getId(), civicHack.getId(), priya.getId(), TeamMember.TeamRole.MEMBER));
        byteForce.incrementSize();
        teamMemberRepository.save(new TeamMember(byteForce.getId(), civicHack.getId(), liam.getId(), TeamMember.TeamRole.MEMBER));
        byteForce.incrementSize();
        teamRepository.save(byteForce);

        invitationRepository.save(new Invitation(byteForce.getId(), civicHack.getId(), maya.getId(), alex.getId(), "Join ByteForce as our Frontend Lead — 1 slot left!"));
        invitationRepository.save(new Invitation(byteForce.getId(), civicHack.getId(), maya.getId(), sofia.getId(), "Join ByteForce as our Product Designer — 1 slot left!"));
    }

    private void saveProfile(
        Long userId,
        String fullName,
        String headline,
        String bio,
        String role,
        int hours,
        String tz,
        String exp,
        String mode,
        Set<String> skills
    ) {
        com.teamup.domain.Profile p = new com.teamup.domain.Profile(userId, fullName, role);
        p.setHeadline(headline);
        p.setBio(bio);
        p.setAvailabilityHours(hours);
        p.setTimezone(tz);
        p.setExperienceLevel(exp);
        p.setPreferredMode(mode);
        p.setGithubUrl("https://github.com/" + fullName.toLowerCase().replaceAll("[^a-z0-9]", ""));
        p.setSkills(skills);
        profileRepository.save(p);
    }
}

