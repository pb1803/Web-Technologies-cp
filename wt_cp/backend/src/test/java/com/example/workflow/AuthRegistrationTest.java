package com.example.workflow;

import com.example.workflow.dto.Requests;
import com.example.workflow.entity.*;
import com.example.workflow.repository.*;
import com.example.workflow.service.WorkflowService;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuthRegistrationTest {
 @Test void registrationAlwaysCreatesEmployeeAndHashesPassword(){
  UserRepository users=mock(UserRepository.class);TaskRepository tasks=mock(TaskRepository.class);CommentRepository comments=mock(CommentRepository.class);ActivityRepository activities=mock(ActivityRepository.class);
  when(users.existsByEmailIgnoreCase("sam@example.com")).thenReturn(false);when(users.save(any())).thenAnswer(i->i.getArgument(0));
  var service=new WorkflowService(users,tasks,comments,activities,new BCryptPasswordEncoder());
  AppUser user=service.register(new Requests.Register("Sam","sam@example.com","password123"));
  assertEquals(Role.EMPLOYEE,user.getRole());assertNotEquals("password123",user.getPasswordHash());assertTrue(new BCryptPasswordEncoder().matches("password123",user.getPasswordHash()));
 }
 @Test void duplicateEmailIsRejected(){
  UserRepository users=mock(UserRepository.class);when(users.existsByEmailIgnoreCase("sam@example.com")).thenReturn(true);
  var service=new WorkflowService(users,mock(TaskRepository.class),mock(CommentRepository.class),mock(ActivityRepository.class),new BCryptPasswordEncoder());
  assertThrows(IllegalArgumentException.class,()->service.register(new Requests.Register("Sam","sam@example.com","password123")));
 }
 @Test void employeeCannotApproveOrSkipWorkflowSteps(){
  UserRepository users=mock(UserRepository.class);TaskRepository tasks=mock(TaskRepository.class);CommentRepository comments=mock(CommentRepository.class);ActivityRepository activities=mock(ActivityRepository.class);
  AppUser employee=mock(AppUser.class);Task task=mock(Task.class);
  when(employee.getId()).thenReturn(8L);when(employee.getRole()).thenReturn(Role.EMPLOYEE);when(task.getAssignee()).thenReturn(employee);when(task.getStatus()).thenReturn(TaskStatus.TODO);when(tasks.findByIdAndDeletedFalse(3L)).thenReturn(Optional.of(task));
  when(employee.getId()).thenReturn(8L);
  var service=new WorkflowService(users,tasks,comments,activities,new BCryptPasswordEncoder());
  AppUser caller=mock(AppUser.class);when(caller.getId()).thenReturn(8L);when(caller.getRole()).thenReturn(Role.EMPLOYEE);
  assertThrows(IllegalArgumentException.class,()->service.status(caller,3L,new Requests.StatusInput(TaskStatus.DONE,null)));
  assertThrows(IllegalArgumentException.class,()->service.status(caller,3L,new Requests.StatusInput(TaskStatus.IN_REVIEW,null)));
  verify(task,never()).setStatus(any());
 }
 @Test void employeeCannotReadAnotherEmployeesTask(){
  UserRepository users=mock(UserRepository.class);TaskRepository tasks=mock(TaskRepository.class);
  AppUser owner=mock(AppUser.class),caller=mock(AppUser.class);Task task=mock(Task.class);
  when(owner.getId()).thenReturn(20L);when(caller.getId()).thenReturn(8L);when(caller.getRole()).thenReturn(Role.EMPLOYEE);when(task.getAssignee()).thenReturn(owner);when(tasks.findByIdAndDeletedFalse(3L)).thenReturn(Optional.of(task));
  var service=new WorkflowService(users,tasks,mock(CommentRepository.class),mock(ActivityRepository.class),new BCryptPasswordEncoder());
  assertThrows(SecurityException.class,()->service.get(caller,3L));
 }

 @Test void adminTaskDeletionRetainsRecordAndAddsAuditEntry(){
  UserRepository users=mock(UserRepository.class);TaskRepository tasks=mock(TaskRepository.class);CommentRepository comments=mock(CommentRepository.class);ActivityRepository activities=mock(ActivityRepository.class);
  AppUser admin=mock(AppUser.class);Task task=mock(Task.class);when(admin.getRole()).thenReturn(Role.ADMIN);when(task.getId()).thenReturn(3L);when(tasks.findByIdAndDeletedFalse(3L)).thenReturn(Optional.of(task));
  var service=new WorkflowService(users,tasks,comments,activities,new BCryptPasswordEncoder());
  service.delete(admin,3L);
  verify(task).markDeleted();verify(activities).save(any());verify(tasks,never()).delete(any());verify(comments,never()).delete(any());
 }
}
