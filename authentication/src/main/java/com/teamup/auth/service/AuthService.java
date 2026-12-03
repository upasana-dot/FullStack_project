package com.teamup.auth.service;

import com.teamup.auth.dto.AuthResponse;
import com.teamup.auth.dto.LoginRequest;
import com.teamup.auth.dto.RegisterRequest;
import com.teamup.auth.dto.UserSummaryDto;
import com.teamup.auth.event.UserRegisteredEvent;
import com.teamup.auth.model.Role;
import com.teamup.auth.model.UserAccount;
import com.teamup.auth.repository.UserAccountRepository;
import com.teamup.auth.security.JwtService;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {

    private final UserAccountRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final ApplicationEventPublisher eventPublisher;

    public AuthService(
        UserAccountRepository userRepository,
        PasswordEncoder passwordEncoder,
        JwtService jwtService,
        ApplicationEventPublisher eventPublisher
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists");
        }

        // Public self-registration allows PARTICIPANT or CAPTAIN, never ADMIN
        Role requestedRole = Role.PARTICIPANT;
        if (request.role() != null && !request.role().isBlank()) {
            try {
                Role parsed = Role.valueOf(request.role().trim().toUpperCase());
                if (parsed == Role.CAPTAIN || parsed == Role.PARTICIPANT) {
                    requestedRole = parsed;
                }
            } catch (IllegalArgumentException ignored) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid role: " + request.role());
            }
        }

        UserAccount saved = userRepository.save(
            new UserAccount(normalizedEmail, passwordEncoder.encode(request.password()), requestedRole)
        );

        String primaryRole = (request.primaryRole() == null || request.primaryRole().isBlank())
            ? "FULLSTACK"
            : request.primaryRole().trim().toUpperCase();

        eventPublisher.publishEvent(
            new UserRegisteredEvent(saved.getId(), saved.getEmail(), request.fullName().trim(), primaryRole)
        );

        String token = jwtService.generateToken(saved.getId(), saved.getEmail(), saved.getRole());
        return new AuthResponse(token, toSummary(saved));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        UserAccount account = userRepository.findByEmailIgnoreCase(request.email().trim())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));

        if (!passwordEncoder.matches(request.password(), account.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }
        if (!account.isEnabled()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Account is disabled");
        }
        if (account.isSuspended()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Account is suspended by an administrator");
        }

        String token = jwtService.generateToken(account.getId(), account.getEmail(), account.getRole());
        return new AuthResponse(token, toSummary(account));
    }

    @Transactional(readOnly = true)
    public UserSummaryDto getUserSummary(Long userId) {
        UserAccount account = userRepository.findById(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        return toSummary(account);
    }

    @Transactional
    public void updateRole(Long userId, Role newRole) {
        UserAccount account = userRepository.findById(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        if (account.getRole() != Role.ADMIN) {
            account.setRole(newRole);
            userRepository.save(account);
        }
    }

    @Transactional
    public UserSummaryDto setSuspended(Long userId, boolean suspended) {
        UserAccount account = userRepository.findById(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        if (account.getRole() == Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot suspend an ADMIN account");
        }
        account.setSuspended(suspended);
        return toSummary(userRepository.save(account));
    }

    public static UserSummaryDto toSummary(UserAccount account) {
        return new UserSummaryDto(
            account.getId(),
            account.getEmail(),
            account.getRole(),
            account.isEnabled(),
            account.isSuspended()
        );
    }
}

