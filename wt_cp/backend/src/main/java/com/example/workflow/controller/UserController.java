package com.example.workflow.controller;
import com.example.workflow.dto.*; import com.example.workflow.entity.AppUser; import com.example.workflow.service.WorkflowService; import jakarta.validation.Valid; import org.springframework.security.core.Authentication; import org.springframework.web.bind.annotation.*; import java.util.*;
@RestController @RequestMapping("/api/users") public class UserController{
 private final WorkflowService service;public UserController(WorkflowService s){service=s;}private AppUser actor(Authentication a){return service.byEmail(a.getName());}
 @GetMapping List<Views.User> list(Authentication a){return service.users(actor(a));}
 @PatchMapping("/{id}/role") Views.User role(Authentication a,@PathVariable long id,@Valid @RequestBody Requests.RoleInput r){return service.role(actor(a),id,r.role());}
 @PatchMapping("/{id}/active") Views.User active(Authentication a,@PathVariable long id,@Valid @RequestBody Requests.ActiveInput r){return service.active(actor(a),id,r.active());}
}
