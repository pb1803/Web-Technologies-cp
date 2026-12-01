package com.example.workflow.repository;
import com.example.workflow.entity.TaskComment; import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface CommentRepository extends JpaRepository<TaskComment,Long>{List<TaskComment> findByTaskIdOrderByCreatedAtAsc(Long id);}
