package com.teamup.service;

import com.teamup.auth.event.UserRegisteredEvent;
import com.teamup.auth.model.UserAccount;
import com.teamup.auth.repository.UserAccountRepository;
import com.teamup.domain.Profile;
import com.teamup.dto.ProfileAndEventDtos.ProfileDto;
import com.teamup.dto.ProfileAndEventDtos.UpdateProfileRequest;
import com.teamup.repository.ProfileRepository;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ProfileService {

    private final ProfileRepository profileRepository;
    private final UserAccountRepository userAccountRepository;

    public ProfileService(ProfileRepository profileRepository, UserAccountRepository userAccountRepository) {
        this.profileRepository = profileRepository;
        this.userAccountRepository = userAccountRepository;
    }

    @EventListener
    @Transactional
    public void onUserRegistered(UserRegisteredEvent event) {
        if (!profileRepository.existsById(event.userId())) {
            Profile profile = new Profile(event.userId(), event.fullName(), event.primaryRole());
            profile.setHeadline(event.primaryRole() + " Hackathon Builder");
            profileRepository.save(profile);
        }
    }

    @Transactional(readOnly = true)
    public ProfileDto getProfile(Long userId) {
        UserAccount user = userAccountRepository.findById(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        Profile profile = profileRepository.findById(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Profile not found"));
        return toDto(user, profile);
    }

    @Transactional
    public ProfileDto updateMyProfile(Long userId, UpdateProfileRequest req) {
        UserAccount user = userAccountRepository.findById(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        Profile profile = profileRepository.findById(userId)
            .orElseGet(() -> new Profile(userId, req.fullName().trim(), req.primaryRole().trim().toUpperCase()));

        profile.setFullName(req.fullName().trim());
        profile.setHeadline(req.headline() == null ? "" : req.headline().trim());
        profile.setBio(req.bio() == null ? "" : req.bio().trim());
        profile.setPrimaryRole(req.primaryRole().trim().toUpperCase());
        profile.setAvailabilityHours(req.availabilityHours());
        profile.setTimezone(req.timezone().trim());
        profile.setExperienceLevel(req.experienceLevel().trim().toUpperCase());
        profile.setPreferredMode(req.preferredMode().trim().toUpperCase());
        profile.setGithubUrl(blankToNull(req.githubUrl()));
        profile.setPortfolioUrl(blankToNull(req.portfolioUrl()));

        if (req.skills() != null) {
            Set<String> cleaned = req.skills().stream()
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .limit(20)
                .collect(Collectors.toCollection(LinkedHashSet::new));
            profile.setSkills(cleaned);
        }

        Profile saved = profileRepository.save(profile);
        return toDto(user, saved);
    }

    public static ProfileDto toDto(UserAccount user, Profile p) {
        return new ProfileDto(
            p.getUserId(),
            user.getEmail(),
            user.getRole().name(),
            p.getFullName(),
            p.getHeadline(),
            p.getBio(),
            p.getPrimaryRole(),
            p.getAvailabilityHours(),
            p.getTimezone(),
            p.getExperienceLevel(),
            p.getPreferredMode(),
            p.getGithubUrl(),
            p.getPortfolioUrl(),
            p.getSkills()
        );
    }

    private static String blankToNull(String val) {
        return (val == null || val.isBlank()) ? null : val.trim();
    }
}

