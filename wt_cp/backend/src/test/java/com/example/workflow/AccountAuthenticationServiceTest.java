package com.example.workflow;

import com.example.workflow.entity.*;
import com.example.workflow.repository.*;
import com.example.workflow.service.AccountAuthenticationService;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AccountAuthenticationServiceTest {
    @Test
    void authenticatesAdminAndManagerUsingTheirDedicatedTables() {
        for (Role role : new Role[]{Role.ADMIN, Role.MANAGER}) {
            AppUser user = mock(AppUser.class);
            when(user.getId()).thenReturn(7L);
            when(user.getRole()).thenReturn(role);
            when(user.isActive()).thenReturn(true);
            when(user.getEmail()).thenReturn("role@workpilot.local");
            String email = "role@workpilot.local";
            var users = mock(UserRepository.class);
            var admins = mock(AdminAccountRepository.class);
            var managers = mock(ManagerAccountRepository.class);
            var encoder = new BCryptPasswordEncoder();
            String hash = encoder.encode("secure-password");
            when(users.findByEmailIgnoreCase(email)).thenReturn(Optional.of(user));
            if (role == Role.ADMIN) {
                AdminAccount account = new AdminAccount(user, email, hash, true);
                when(admins.findByEmailIgnoreCase(email)).thenReturn(Optional.of(account));
            } else {
                ManagerAccount account = new ManagerAccount(user, email, hash, true);
                when(managers.findByEmailIgnoreCase(email)).thenReturn(Optional.of(account));
            }
            var auth = new AccountAuthenticationService(users, admins, managers, encoder, mock(AuthenticationManager.class));
            assertSame(user, auth.authenticate("role@workpilot.local", "secure-password", role));
        }
    }

    @Test
    void rejectsIncorrectPasswordRoleMismatchAndInactiveRoleAccount() {
        AppUser user = mock(AppUser.class);
        when(user.getId()).thenReturn(7L);
        when(user.getRole()).thenReturn(Role.MANAGER);
        when(user.isActive()).thenReturn(true);
        when(user.getEmail()).thenReturn("manager@workpilot.local");
        String email = "manager@workpilot.local";
        var users = mock(UserRepository.class);
        var managers = mock(ManagerAccountRepository.class);
        when(users.findByEmailIgnoreCase(email)).thenReturn(Optional.of(user));
        ManagerAccount inactiveAccount = new ManagerAccount(user, email, new BCryptPasswordEncoder().encode("right"), false);
        when(managers.findByEmailIgnoreCase(email)).thenReturn(Optional.of(inactiveAccount));
        var auth = new AccountAuthenticationService(users, mock(AdminAccountRepository.class), managers,
                new BCryptPasswordEncoder(), mock(AuthenticationManager.class));
        assertThrows(BadCredentialsException.class, () -> auth.authenticate("manager@workpilot.local", "wrong", Role.MANAGER));
        assertThrows(BadCredentialsException.class, () -> auth.authenticate("manager@workpilot.local", "right", Role.ADMIN));
        assertThrows(BadCredentialsException.class, () -> auth.authenticate("manager@workpilot.local", "right", Role.MANAGER));
    }
}
