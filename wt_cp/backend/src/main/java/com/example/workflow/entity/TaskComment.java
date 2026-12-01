package com.example.workflow.entity;
import jakarta.persistence.*; import java.time.Instant;
@Entity @Table(name="task_comments")
public class TaskComment {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(optional=false) private Task task; @ManyToOne(optional=false) private AppUser author;
 @Column(nullable=false,length=2000) private String body; @Column(nullable=false,updatable=false) private Instant createdAt=Instant.now();
 protected TaskComment(){} public TaskComment(Task t,AppUser a,String b){task=t;author=a;body=b;}
 public Long getId(){return id;} public Task getTask(){return task;} public AppUser getAuthor(){return author;} public String getBody(){return body;} public Instant getCreatedAt(){return createdAt;}
}
