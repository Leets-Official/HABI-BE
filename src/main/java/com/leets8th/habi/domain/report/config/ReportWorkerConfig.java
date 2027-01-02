package com.leets8th.habi.domain.report.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "habi.report.worker-enabled", havingValue = "true")
public class ReportWorkerConfig {
}
