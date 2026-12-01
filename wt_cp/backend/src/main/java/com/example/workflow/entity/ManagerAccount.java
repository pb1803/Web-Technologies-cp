package com.example.workflow.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "manager_users")
public class ManagerAccount extends RoleAccount {
    protected ManagerAccount() {}
    public ManagerAccount(AppUser user, String email, String passwordHash, boolean active) {
        super(user, email, passwordHash, active);
    }
}
