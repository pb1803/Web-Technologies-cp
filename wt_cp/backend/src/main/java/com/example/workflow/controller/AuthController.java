package com.example.workflow.controller;
import com.example.workflow.dto.*; import com.example.workflow.security.JwtService; import com.example.workflow.service.AccountAuthenticationService; import com.example.workflow.service.WorkflowService; import jakarta.validation.Valid; import org.springframework.http.*; import org.springframework.web.bind.annotation.*; import java.util.Map;
@RestController @RequestMapping("/api/auth")
public class AuthController {
 private final WorkflowService service; private final JwtService jwt; private final AccountAuthenticationService authentication;
 public AuthController(WorkflowService s,JwtService j,AccountAuthenticationService a){service=s;jwt=j;authentication=a;}
 @PostMapping("/register") ResponseEntity<?> register(@Valid @RequestBody Requests.Register r){var u=service.register(r);return ResponseEntity.status(201).body(Map.of("token",jwt.issue(u),"user",Views.User.of(u)));}
 @PostMapping("/login") Views.Auth login(@Valid @RequestBody Requests.Login r){var u=authentication.authenticate(r.email(),r.password(),r.role());return new Views.Auth(jwt.issue(u),Views.User.of(u));}
}
