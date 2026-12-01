package com.example.workflow.entity;
import jakarta.persistence.*; import java.time.Instant;
@Entity @Table(name="task_activity")
public class TaskActivity {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(optional=false) private Task task; @ManyToOne(optional=false) private AppUser actor;
 @Column(nullable=false,length=100) private String action; @Column(length=1000) private String details;
 @Column(nullable=false,updatable=false) private Instant createdAt=Instant.now();
 protected TaskActivity(){} public TaskActivity(Task t,AppUser a,String action,String details){task=t;actor=a;this.action=action;this.details=details;}
 public Long getId(){return id;} public Task getTask(){return task;} public AppUser getActor(){return actor;} public String getAction(){return action;} public String getDetails(){return details;} public Instant getCreatedAt(){return createdAt;}
}
