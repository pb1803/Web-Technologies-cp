package com.example.workflow.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Profile;

@Configuration(proxyBeanMethods = false)
@Profile("demo & !prod & !production")
@EnableConfigurationProperties(DemoAccountProperties.class)
@Import(DemoAccountInitializer.class)
public class DemoAccountConfiguration {}
