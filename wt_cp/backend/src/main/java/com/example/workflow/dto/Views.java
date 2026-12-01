package com.example.workflow.dto;
import com.example.workflow.entity.*; import java.time.*;
public final class Views { private Views(){}
 public record User(Long id,String name,String email,Role role,boolean active,Instant createdAt){public static User of(AppUser u){return new User(u.getId(),u.getName(),u.getEmail(),u.getRole(),u.isActive(),u.getCreatedAt());}}
 public record Auth(String token,User user){}
 public record TaskView(Long id,String title,String description,User assignee,User createdBy,Priority priority,TaskStatus status,LocalDate dueDate,Instant createdAt,Instant updatedAt){public static TaskView of(Task t){return new TaskView(t.getId(),t.getTitle(),t.getDescription(),User.of(t.getAssignee()),User.of(t.getCreatedBy()),t.getPriority(),t.getStatus(),t.getDueDate(),t.getCreatedAt(),t.getUpdatedAt());}}
 public record CommentView(Long id,User author,String body,Instant createdAt){public static CommentView of(TaskComment c){return new CommentView(c.getId(),User.of(c.getAuthor()),c.getBody(),c.getCreatedAt());}}
 public record ActivityView(Long id,User actor,String action,String details,Instant createdAt){public static ActivityView of(TaskActivity a){return new ActivityView(a.getId(),User.of(a.getActor()),a.getAction(),a.getDetails(),a.getCreatedAt());}}
}
