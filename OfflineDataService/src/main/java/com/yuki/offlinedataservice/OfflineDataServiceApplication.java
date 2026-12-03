package com.yuki.offlinedataservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication(scanBasePackages = {"com.yuki.offlinedataservice", "com.yuki.common"})
@EnableFeignClients(basePackages = "com.yuki.offlinedataservice.client")
public class OfflineDataServiceApplication {
    
    public static void main(String[] args) {
        SpringApplication.run(OfflineDataServiceApplication.class, args);
    }
    
}
