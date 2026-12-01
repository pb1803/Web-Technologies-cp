package com.example.workflow.dto;
import com.example.workflow.entity.*; import jakarta.validation.constraints.*; import java.time.LocalDate;
public final class Requests { private Requests(){} 
 public record Register(@NotBlank @Size(max=100) String name,@NotBlank @Email @Size(max=200) String email,@NotBlank @Size(min=8,max=72) String password){}
 public record Login(@NotBlank @Email String email,@NotBlank String password,Role role){}
 public record TaskInput(@NotBlank @Size(max=180) String title,@Size(max=4000) String description,@NotNull Long assigneeId,@NotNull Priority priority,LocalDate dueDate){}
 public record StatusInput(@NotNull TaskStatus status,@Size(max=1000) String comment){}
 public record CommentInput(@NotBlank @Size(max=2000) String body){}
 public record RoleInput(@NotNull Role role){}
 public record ActiveInput(@NotNull Boolean active){}
}
