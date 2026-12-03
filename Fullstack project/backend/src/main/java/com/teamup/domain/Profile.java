package com.teamup.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "profiles")
public class Profile {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "full_name", nullable = false, length = 120)
    private String fullName;

    @Column(nullable = false, length = 180)
    private String headline = "";

    @Column(nullable = false, columnDefinition = "TEXT")
    private String bio = "";

    @Column(name = "primary_role", nullable = false, length = 64)
    private String primaryRole = "FULLSTACK";

    @Column(name = "availability_hours", nullable = false)
    private Integer availabilityHours = 6;

    @Column(nullable = false, length = 64)
    private String timezone = "UTC+0";

    @Column(name = "experience_level", nullable = false, length = 32)
    private String experienceLevel = "INTERMEDIATE";

    @Column(name = "preferred_mode", nullable = false, length = 32)
    private String preferredMode = "HYBRID";

    @Column(name = "github_url", length = 255)
    private String githubUrl;

    @Column(name = "portfolio_url", length = 255)
    private String portfolioUrl;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt = OffsetDateTime.now();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "profile_skills", joinColumns = @JoinColumn(name = "profile_user_id"))
    @Column(name = "skill", nullable = false, length = 64)
    private Set<String> skills = new LinkedHashSet<>();

    protected Profile() {
    }

    public Profile(Long userId, String fullName, String primaryRole) {
        this.userId = userId;
        this.fullName = fullName;
        this.primaryRole = primaryRole == null ? "FULLSTACK" : primaryRole;
        this.updatedAt = OffsetDateTime.now();
    }

    @PreUpdate
    @PrePersist
    protected void touch() {
        this.updatedAt = OffsetDateTime.now();
    }

    public Long getUserId() { return userId; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getHeadline() { return headline; }
    public void setHeadline(String headline) { this.headline = headline == null ? "" : headline; }
    public String getBio() { return bio; }
    public void setBio(String bio) { this.bio = bio == null ? "" : bio; }
    public String getPrimaryRole() { return primaryRole; }
    public void setPrimaryRole(String primaryRole) { this.primaryRole = primaryRole; }
    public Integer getAvailabilityHours() { return availabilityHours; }
    public void setAvailabilityHours(Integer availabilityHours) { this.availabilityHours = availabilityHours; }
    public String getTimezone() { return timezone; }
    public void setTimezone(String timezone) { this.timezone = timezone; }
    public String getExperienceLevel() { return experienceLevel; }
    public void setExperienceLevel(String experienceLevel) { this.experienceLevel = experienceLevel; }
    public String getPreferredMode() { return preferredMode; }
    public void setPreferredMode(String preferredMode) { this.preferredMode = preferredMode; }
    public String getGithubUrl() { return githubUrl; }
    public void setGithubUrl(String githubUrl) { this.githubUrl = githubUrl; }
    public String getPortfolioUrl() { return portfolioUrl; }
    public void setPortfolioUrl(String portfolioUrl) { this.portfolioUrl = portfolioUrl; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public Set<String> getSkills() { return skills; }
    public void setSkills(Set<String> skills) {
        this.skills = skills == null ? new LinkedHashSet<>() : new LinkedHashSet<>(skills);
    }
}

