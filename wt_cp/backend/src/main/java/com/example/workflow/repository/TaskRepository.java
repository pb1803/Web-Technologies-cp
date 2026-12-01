package com.example.workflow.repository;
import com.example.workflow.entity.*; import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface TaskRepository extends JpaRepository<Task,Long>{List<Task> findAllByDeletedFalseOrderByUpdatedAtDesc(); List<Task> findByAssigneeIdAndDeletedFalseOrderByUpdatedAtDesc(Long id); Optional<Task> findByIdAndDeletedFalse(Long id);}
