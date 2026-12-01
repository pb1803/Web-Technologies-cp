package com.example.workflow.exception;
import org.springframework.http.*; import org.springframework.web.bind.MethodArgumentNotValidException; import org.springframework.web.bind.annotation.*; import java.util.*;
@RestControllerAdvice public class ApiExceptionHandler{
 @ExceptionHandler(org.springframework.security.core.AuthenticationException.class) ResponseEntity<?> unauthenticated(){return ResponseEntity.status(401).body(Map.of("error","Invalid email or password"));}
 @ExceptionHandler(IllegalArgumentException.class) ResponseEntity<?> bad(IllegalArgumentException e){return ResponseEntity.badRequest().body(Map.of("error",e.getMessage()));}
 @ExceptionHandler(NoSuchElementException.class) ResponseEntity<?> missing(){return ResponseEntity.status(404).body(Map.of("error","Resource not found"));}
 @ExceptionHandler(SecurityException.class) ResponseEntity<?> forbidden(){return ResponseEntity.status(403).body(Map.of("error","You do not have permission to access this resource"));}
 @ExceptionHandler(MethodArgumentNotValidException.class) ResponseEntity<?> invalid(MethodArgumentNotValidException e){return ResponseEntity.badRequest().body(Map.of("error","Request validation failed"));}
}
