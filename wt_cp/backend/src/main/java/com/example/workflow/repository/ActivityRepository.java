package com.example.workflow.repository;
import com.example.workflow.entity.TaskActivity; import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface ActivityRepository extends JpaRepository<TaskActivity,Long>{List<TaskActivity> findByTaskIdOrderByCreatedAtAsc(Long id);}
