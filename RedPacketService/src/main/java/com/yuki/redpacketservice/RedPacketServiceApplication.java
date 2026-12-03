package com.yuki.redpacketservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;

@SpringBootApplication(exclude = {DataSourceAutoConfiguration.class}, scanBasePackages = {"com.yuki.redpacketservice", "com.yuki.common"})
public class RedPacketServiceApplication {
    
    public static void main(String[] args) {
        SpringApplication.run(RedPacketServiceApplication.class, args);
    }
    
}
