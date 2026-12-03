package com.teamup.controller;

import com.teamup.auth.security.AuthPrincipal;
import com.teamup.dto.ProfileAndEventDtos.ProfileDto;
import com.teamup.dto.ProfileAndEventDtos.UpdateProfileRequest;
import com.teamup.service.ProfileService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/profiles")
public class ProfileController {

    private final ProfileService profileService;

    public ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping("/me")
    public ProfileDto getMyProfile(@AuthenticationPrincipal AuthPrincipal principal) {
        return profileService.getProfile(principal.getUserId());
    }

    @PutMapping("/me")
    public ProfileDto updateMyProfile(
        @AuthenticationPrincipal AuthPrincipal principal,
        @Valid @RequestBody UpdateProfileRequest request
    ) {
        return profileService.updateMyProfile(principal.getUserId(), request);
    }

    @GetMapping("/{userId}")
    public ProfileDto getUserProfile(@PathVariable Long userId) {
        return profileService.getProfile(userId);
    }
}

