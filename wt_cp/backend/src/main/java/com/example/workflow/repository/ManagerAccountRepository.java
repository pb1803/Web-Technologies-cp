package com.example.workflow.repository;

import com.example.workflow.entity.ManagerAccount;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ManagerAccountRepository extends JpaRepository<ManagerAccount, Long> {
    Optional<ManagerAccount> findByEmailIgnoreCase(String email);
}
