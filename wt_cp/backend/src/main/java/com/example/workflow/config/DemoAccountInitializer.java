package com.example.workflow.config;

import com.example.workflow.entity.AppUser;
import com.example.workflow.entity.AdminAccount;
import com.example.workflow.entity.ManagerAccount;
import com.example.workflow.entity.Role;
import com.example.workflow.repository.AdminAccountRepository;
import com.example.workflow.repository.ManagerAccountRepository;
import com.example.workflow.repository.UserRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Profile("demo & !prod & !production")
public class DemoAccountInitializer implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DemoAccountInitializer.class);
    private final UserRepository users;
    private final AdminAccountRepository admins;
    private final ManagerAccountRepository managers;
    private final PasswordEncoder passwordEncoder;
    private final DemoAccountProperties properties;

    public DemoAccountInitializer(UserRepository users, AdminAccountRepository admins,
                                  ManagerAccountRepository managers, PasswordEncoder passwordEncoder,
                                  DemoAccountProperties properties) {
        this.users = users;
        this.admins = admins;
        this.managers = managers;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        for (DemoAccountProperties.Account account : properties.accounts()) {
            if (account.role() == Role.ADMIN && admins.findByEmailIgnoreCase(account.email()).isPresent()) continue;
            if (account.role() == Role.MANAGER && managers.findByEmailIgnoreCase(account.email()).isPresent()) continue;
            if (account.role() != Role.ADMIN && account.role() != Role.MANAGER && account.role() != Role.EMPLOYEE) {
                throw new IllegalStateException("Only EMPLOYEE, ADMIN, and MANAGER accounts are initialized by the demo profile");
            }

            AppUser user = users.findByEmailIgnoreCase(account.email()).orElse(null);
            if (user != null && user.getRole() != account.role()) {
                // A matching existing user is never promoted or otherwise modified during initialization.
                log.warn("Skipping local demo provisioning for {} because that email already has another role", account.email());
                continue;
            }
            String hash;
            boolean active;
            if (user == null) {
                hash = passwordEncoder.encode(account.password());
                user = users.saveAndFlush(new AppUser(account.name(), account.email(), hash, account.role()));
                active = true;
            } else {
                hash = user.getPasswordHash();
                active = user.isActive();
            }
            if (account.role() == Role.ADMIN) admins.save(new AdminAccount(user, user.getEmail(), hash, active));
            else if (account.role() == Role.MANAGER) managers.save(new ManagerAccount(user, user.getEmail(), hash, active));
        }
    }
}
