package com.example.workflow.service;

import com.example.workflow.entity.AppUser;
import com.example.workflow.entity.Role;
import com.example.workflow.repository.AdminAccountRepository;
import com.example.workflow.repository.ManagerAccountRepository;
import com.example.workflow.repository.UserRepository;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AccountAuthenticationService {
    private final UserRepository users;
    private final AdminAccountRepository admins;
    private final ManagerAccountRepository managers;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager employeeAuthentication;

    public AccountAuthenticationService(UserRepository users,
                                        AdminAccountRepository admins,
                                        ManagerAccountRepository managers,
                                        PasswordEncoder passwordEncoder,
                                        AuthenticationManager employeeAuthentication) {
        this.users = users;
        this.admins = admins;
        this.managers = managers;
        this.passwordEncoder = passwordEncoder;
        this.employeeAuthentication = employeeAuthentication;
    }

    public AppUser authenticate(String email, String password, Role selectedRole) {
        AppUser user = users.findByEmailIgnoreCase(email)
                .filter(AppUser::isActive)
                .orElseThrow(AccountAuthenticationService::invalidCredentials);
        Role role = selectedRole == null ? user.getRole() : selectedRole;
        if (role != user.getRole()) throw invalidCredentials();

        if (role == Role.EMPLOYEE) {
            employeeAuthentication.authenticate(new UsernamePasswordAuthenticationToken(email, password));
            return user;
        }

        boolean valid = role == Role.ADMIN
                ? admins.findByEmailIgnoreCase(email)
                    .filter(account -> account.isActive() && account.getUser().getId().equals(user.getId()))
                    .map(account -> passwordEncoder.matches(password, account.getPasswordHash())).orElse(false)
                : managers.findByEmailIgnoreCase(email)
                    .filter(account -> account.isActive() && account.getUser().getId().equals(user.getId()))
                    .map(account -> passwordEncoder.matches(password, account.getPasswordHash())).orElse(false);
        if (!valid) throw invalidCredentials();
        return user;
    }

    private static BadCredentialsException invalidCredentials() {
        return new BadCredentialsException("Invalid email or password");
    }
}
