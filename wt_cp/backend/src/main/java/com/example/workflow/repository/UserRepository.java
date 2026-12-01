package com.example.workflow.repository;
import com.example.workflow.entity.*; import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface UserRepository extends JpaRepository<AppUser,Long>{Optional<AppUser> findByEmailIgnoreCase(String email); boolean existsByEmailIgnoreCase(String email); long countByRoleAndActiveTrue(Role role); List<AppUser> findAllByOrderByNameAsc();}
