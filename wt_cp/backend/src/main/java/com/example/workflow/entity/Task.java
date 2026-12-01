package com.example.workflow.entity;

import jakarta.persistence.*;
import java.time.*;

@Entity @Table(name="tasks")
public class Task {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(nullable=false) private String title;
    @Column(length=4000) private String description;
    @ManyToOne(optional=false) @JoinColumn(name="assignee_id") private AppUser assignee;
    @ManyToOne(optional=false) @JoinColumn(name="created_by_id") private AppUser createdBy;
    @Enumerated(EnumType.STRING) @Column(nullable=false) private Priority priority=Priority.MEDIUM;
    @Enumerated(EnumType.STRING) @Column(nullable=false) private TaskStatus status=TaskStatus.TODO;
    @Column(nullable=false) private boolean deleted=false;
    private LocalDate dueDate;
    @Column(nullable=false,updatable=false) private Instant createdAt=Instant.now();
    @Column(nullable=false) private Instant updatedAt=Instant.now();
    protected Task() {}
    public Task(String title,String description,AppUser assignee,AppUser createdBy,Priority priority,LocalDate dueDate){this.title=title;this.description=description;this.assignee=assignee;this.createdBy=createdBy;this.priority=priority;this.dueDate=dueDate;}
    @PreUpdate void touch(){updatedAt=Instant.now();}
    public Long getId(){return id;} public String getTitle(){return title;} public void setTitle(String v){title=v;} public String getDescription(){return description;} public void setDescription(String v){description=v;}
    public AppUser getAssignee(){return assignee;} public void setAssignee(AppUser v){assignee=v;} public AppUser getCreatedBy(){return createdBy;} public Priority getPriority(){return priority;} public void setPriority(Priority v){priority=v;}
    public TaskStatus getStatus(){return status;} public void setStatus(TaskStatus v){status=v;} public LocalDate getDueDate(){return dueDate;} public void setDueDate(LocalDate v){dueDate=v;}
    public boolean isDeleted(){return deleted;} public void markDeleted(){deleted=true;}
    public Instant getCreatedAt(){return createdAt;} public Instant getUpdatedAt(){return updatedAt;}
}
