package com.example.workflow;

import com.example.workflow.entity.AppUser;
import com.example.workflow.entity.Role;
import com.example.workflow.security.JwtService;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {
    private static final String SECRET = "test-only-secret-that-is-at-least-32-bytes";

    @Test
    void issuesSignedTokenWithUserEmailSubject() {
        JwtService service = new JwtService(SECRET, 60_000);
        String token = service.issue(new AppUser("Sam", "sam@example.com", "hash", Role.EMPLOYEE));

        assertFalse(token.isBlank());
        assertEquals("sam@example.com", service.subject(token));
    }

    @Test
    void rejectsTamperedToken() {
        JwtService service = new JwtService(SECRET, 60_000);
        String token = service.issue(new AppUser("Sam", "sam@example.com", "hash", Role.EMPLOYEE));
        int signatureStart = token.lastIndexOf('.') + 1;
        char replacement = token.charAt(signatureStart) == 'a' ? 'b' : 'a';
        String tampered = token.substring(0, signatureStart) + replacement + token.substring(signatureStart + 1);

        assertThrows(JwtException.class, () -> service.subject(tampered));
    }

    @Test
    void rejectsExpiredToken() {
        JwtService service = new JwtService(SECRET, -1);
        String token = service.issue(new AppUser("Sam", "sam@example.com", "hash", Role.EMPLOYEE));

        assertThrows(JwtException.class, () -> service.subject(token));
    }

    @Test
    void rejectsWeakSigningSecret() {
        assertThrows(IllegalStateException.class, () -> new JwtService("too-short", 60_000));
    }
}
