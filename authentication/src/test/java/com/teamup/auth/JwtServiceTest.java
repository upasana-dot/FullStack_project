package com.teamup.auth;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamup.auth.model.Role;
import com.teamup.auth.security.AuthPrincipal;
import com.teamup.auth.security.JwtProperties;
import com.teamup.auth.security.JwtService;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    @Test
    void generatesAndValidatesTokenWithRoleAndUserId() {
        JwtProperties props = new JwtProperties();
        props.setSecret("UnitTestJwtSecretKeyThatIsLongEnoughForHmacSha256!!");
        props.setExpirationMs(3600_000L);

        JwtService jwtService = new JwtService(props, new ObjectMapper());
        String token = jwtService.generateToken(42L, "maya@teamup.dev", Role.CAPTAIN);

        AuthPrincipal principal = jwtService.parseAndValidate(token);
        assertEquals(42L, principal.getUserId());
        assertEquals("maya@teamup.dev", principal.getEmail());
        assertEquals(Role.CAPTAIN, principal.getRole());
    }

    @Test
    void rejectsTamperedToken() {
        JwtProperties props = new JwtProperties();
        props.setSecret("UnitTestJwtSecretKeyThatIsLongEnoughForHmacSha256!!");
        props.setExpirationMs(3600_000L);

        JwtService jwtService = new JwtService(props, new ObjectMapper());
        String token = jwtService.generateToken(7L, "alex@teamup.dev", Role.PARTICIPANT);
        String tampered = token.substring(0, token.length() - 2) + "XX";

        assertThrows(IllegalArgumentException.class, () -> jwtService.parseAndValidate(tampered));
    }
}

