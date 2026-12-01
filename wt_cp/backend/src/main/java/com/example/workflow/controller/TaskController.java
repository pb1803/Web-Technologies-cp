package com.example.workflow.controller;
import com.example.workflow.dto.*; import com.example.workflow.entity.AppUser; import com.example.workflow.service.WorkflowService; import jakarta.validation.Valid; import org.springframework.security.core.Authentication; import org.springframework.web.bind.annotation.*; import java.util.*;
@RestController @RequestMapping("/api") public class TaskController{
 private final WorkflowService service; public TaskController(WorkflowService s){service=s;} private AppUser actor(Authentication a){return service.byEmail(a.getName());}
 @GetMapping("/tasks") List<Views.TaskView> list(Authentication a,@RequestParam(required=false)String status,@RequestParam(required=false)String priority,@RequestParam(required=false)String search){return service.list(actor(a),status,priority,search);}
 @GetMapping("/tasks/{id}") Views.TaskView get(Authentication a,@PathVariable long id){return service.get(actor(a),id);}
 @PostMapping("/tasks") Views.TaskView create(Authentication a,@Valid @RequestBody Requests.TaskInput r){return service.create(actor(a),r);}
 @PutMapping("/tasks/{id}") Views.TaskView update(Authentication a,@PathVariable long id,@Valid @RequestBody Requests.TaskInput r){return service.update(actor(a),id,r);}
 @PatchMapping("/tasks/{id}/status") Views.TaskView status(Authentication a,@PathVariable long id,@Valid @RequestBody Requests.StatusInput r){return service.status(actor(a),id,r);}
 @DeleteMapping("/tasks/{id}") void delete(Authentication a,@PathVariable long id){service.delete(actor(a),id);}
 @GetMapping("/tasks/{id}/comments") List<Views.CommentView> comments(Authentication a,@PathVariable long id){return service.comments(actor(a),id);}
 @PostMapping("/tasks/{id}/comments") Views.CommentView comment(Authentication a,@PathVariable long id,@Valid @RequestBody Requests.CommentInput r){return service.comment(actor(a),id,r.body());}
 @GetMapping("/tasks/{id}/activity") List<Views.ActivityView> activity(Authentication a,@PathVariable long id){return service.activity(actor(a),id);}
 @GetMapping("/dashboard/stats") Map<String,Long> stats(Authentication a){return service.stats(actor(a));}
}
