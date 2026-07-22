package com.airedis;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.airedis.dao.mapper")
public class AirEdisApplication {

    public static void main(String[] args) {
        SpringApplication.run(AirEdisApplication.class, args);
    }
}
