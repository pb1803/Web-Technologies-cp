package com.example.workflow;

import com.example.workflow.config.DemoAccountConfiguration;
import com.example.workflow.config.DemoAccountInitializer;
import com.example.workflow.config.DemoAccountProperties;
import com.example.workflow.entity.*;
import com.example.workflow.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DemoAccountInitializerTest {
    private static final List<DemoAccountProperties.Account> ACCOUNTS = List.of(
            new DemoAccountProperties.Account("Demo Admin", "admin@workpilot.local", "AdminDemo@2026", Role.ADMIN),
            new DemoAccountProperties.Account("Demo Manager", "manager@workpilot.local", "ManagerDemo@2026", Role.MANAGER),
            new DemoAccountProperties.Account("Demo Employee", "employee@workpilot.local", "EmployeeDemo@2026", Role.EMPLOYEE));

    @Test
    void initializesDedicatedRoleAccountsWithBcryptAndMatchingUserProfiles() {
        UserRepository users = mock(UserRepository.class);
        AdminAccountRepository admins = mock(AdminAccountRepository.class);
        ManagerAccountRepository managers = mock(ManagerAccountRepository.class);
        var encoder = new BCryptPasswordEncoder();
        when(users.findByEmailIgnoreCase(any())).thenReturn(Optional.empty());
        when(users.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        when(admins.findByEmailIgnoreCase(any())).thenReturn(Optional.empty());
        when(managers.findByEmailIgnoreCase(any())).thenReturn(Optional.empty());

        new DemoAccountInitializer(users, admins, managers, encoder, new DemoAccountProperties(ACCOUNTS)).run(null);

        var userCaptor = org.mockito.ArgumentCaptor.forClass(AppUser.class);
        verify(users, times(3)).saveAndFlush(userCaptor.capture());
        // Employee uses the existing shared users table; only the two privileged roles have dedicated account tables.
        assertEquals(List.of(Role.ADMIN, Role.MANAGER, Role.EMPLOYEE), userCaptor.getAllValues().stream().map(AppUser::getRole).toList());
        var adminCaptor = org.mockito.ArgumentCaptor.forClass(AdminAccount.class);
        var managerCaptor = org.mockito.ArgumentCaptor.forClass(ManagerAccount.class);
        verify(admins).save(adminCaptor.capture());
        verify(managers).save(managerCaptor.capture());
        assertPassword(ACCOUNTS.get(0), adminCaptor.getValue().getPasswordHash(), encoder);
        assertPassword(ACCOUNTS.get(1), managerCaptor.getValue().getPasswordHash(), encoder);
        assertPassword(ACCOUNTS.get(2), userCaptor.getAllValues().get(2).getPasswordHash(), encoder);
        assertEquals("admin@workpilot.local", adminCaptor.getValue().getEmail());
        assertEquals("manager@workpilot.local", managerCaptor.getValue().getEmail());
    }

    @Test
    void doesNotChangeExistingRoleAccountsOrPromoteAnExistingEmployee() {
        UserRepository users = mock(UserRepository.class);
        AdminAccountRepository admins = mock(AdminAccountRepository.class);
        ManagerAccountRepository managers = mock(ManagerAccountRepository.class);
        when(admins.findByEmailIgnoreCase("admin@workpilot.local")).thenReturn(Optional.of(mock(AdminAccount.class)));
        AppUser employee = new AppUser("Existing", "manager@workpilot.local", "existing-hash", Role.EMPLOYEE);
        when(managers.findByEmailIgnoreCase("manager@workpilot.local")).thenReturn(Optional.empty());
        when(users.findByEmailIgnoreCase("manager@workpilot.local")).thenReturn(Optional.of(employee));
        when(users.findByEmailIgnoreCase("employee@workpilot.local")).thenReturn(Optional.of(
                new AppUser("Existing Employee", "employee@workpilot.local", "employee-existing-hash", Role.EMPLOYEE)));

        new DemoAccountInitializer(users, admins, managers, new BCryptPasswordEncoder(), new DemoAccountProperties(ACCOUNTS)).run(null);

        verify(users, never()).saveAndFlush(any());
        verify(admins, never()).save(any());
        verify(managers, never()).save(any());
        assertEquals(Role.EMPLOYEE, employee.getRole());
        assertEquals("existing-hash", employee.getPasswordHash());
    }

    @Test
    void demoInitializerIsOnlyRegisteredForDemoAndNeverForProductionProfiles() {
        assertProfile("demo", true);
        assertProfile("default", false);
        assertProfile("prod", false);
        assertProfile("demo", false, "prod");
        assertProfile("demo", false, "production");
    }

    private static void assertPassword(DemoAccountProperties.Account expected, String hash, PasswordEncoder encoder) {
        assertNotEquals(expected.password(), hash);
        assertTrue(encoder.matches(expected.password(), hash));
    }

    private void assertProfile(String profile, boolean expected, String... additionalProfiles) {
        try (var context = new AnnotationConfigApplicationContext()) {
            String[] profiles = new String[1 + additionalProfiles.length];
            profiles[0] = profile;
            System.arraycopy(additionalProfiles, 0, profiles, 1, additionalProfiles.length);
            context.getEnvironment().setActiveProfiles(profiles);
            context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test", Map.of(
                    "app.demo.accounts[0].name", "Demo Admin",
                    "app.demo.accounts[0].email", "admin@workpilot.local",
                    "app.demo.accounts[0].password", "AdminDemo@2026",
                    "app.demo.accounts[0].role", "ADMIN")));
            context.registerBean(UserRepository.class, () -> mock(UserRepository.class));
            context.registerBean(AdminAccountRepository.class, () -> mock(AdminAccountRepository.class));
            context.registerBean(ManagerAccountRepository.class, () -> mock(ManagerAccountRepository.class));
            context.registerBean(PasswordEncoder.class, () -> new BCryptPasswordEncoder());
            context.register(DemoAccountConfiguration.class);
            context.refresh();
            assertEquals(expected, context.getBeansOfType(DemoAccountInitializer.class).size() == 1);
        }
    }
}
