package com.example.workflow.config;

import com.example.workflow.entity.Role;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "app.demo")
public record DemoAccountProperties(List<Account> accounts) {
    public DemoAccountProperties {
        accounts = List.copyOf(accounts);
    }

    public record Account(String name, String email, String password, Role role) {}
}
