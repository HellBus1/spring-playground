package com.springplayground.multithreading.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(MultithreadingProperties.class)
public class MultithreadingConfig {
}
