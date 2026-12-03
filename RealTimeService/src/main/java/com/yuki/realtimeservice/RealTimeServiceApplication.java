package com.yuki.realtimeservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication(exclude = {DataSourceAutoConfiguration.class}, scanBasePackages = {"com.yuki.realtimeservice", "com.yuki.common"})
@EnableFeignClients(basePackages = "com.yuki.realtimeservice.client")
public class RealTimeServiceApplication {
    
    public static void main(String[] args) {
        SpringApplication.run(RealTimeServiceApplication.class, args);
    }
    
}
