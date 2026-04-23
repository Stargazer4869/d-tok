package com.dtok.feature;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = {"com.dtok.feature", "com.dtok.common"})
public class FeatureWorkerApplication {

    public static void main(String[] args) {
        SpringApplication.run(FeatureWorkerApplication.class, args);
    }
}
