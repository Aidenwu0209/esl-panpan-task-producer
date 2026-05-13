package com.aidenwu.eslpanpan.taskproducer;

import com.aidenwu.eslpanpan.taskproducer.config.TaskReconciliationProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties(TaskReconciliationProperties.class)
public class EslPanpanTaskProducerApplication {

    public static void main(String[] args) {
        SpringApplication.run(EslPanpanTaskProducerApplication.class, args);
    }
}
