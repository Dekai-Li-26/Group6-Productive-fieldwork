package com.lidekai.smartpool;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.lidekai.smartpool.mapper")
public class SmartPoolApplication {

    public static void main(String[] args) {
        SpringApplication.run(SmartPoolApplication.class, args);
    }
}
