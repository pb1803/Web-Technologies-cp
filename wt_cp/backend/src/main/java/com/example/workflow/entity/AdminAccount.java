package com.example.workflow.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "admin_users")
public class AdminAccount extends RoleAccount {
    protected AdminAccount() {}
    public AdminAccount(AppUser user, String email, String passwordHash, boolean active) {
        super(user, email, passwordHash, active);
    }
}
