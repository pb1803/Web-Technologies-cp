package com.example.workflow.config;
import com.example.workflow.repository.UserRepository; import org.springframework.context.annotation.*; import org.springframework.security.authentication.*; import org.springframework.security.core.userdetails.*;
@Configuration public class AuthConfig{
 @Bean UserDetailsService userDetailsService(UserRepository users){return email->users.findByEmailIgnoreCase(email).filter(u->u.isActive()).map(u->User.withUsername(u.getEmail()).password(u.getPasswordHash()).roles(u.getRole().name()).build()).orElseThrow(()->new UsernameNotFoundException("Invalid credentials"));}
 @Bean AuthenticationManager authenticationManager(org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration c)throws Exception{return c.getAuthenticationManager();}
}
