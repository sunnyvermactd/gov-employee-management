package com.gov.ems;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.boot.autoconfigure.domain.EntityScan;

@SpringBootApplication
@EnableCaching
@EntityScan(basePackages = "com.gov.ems.entity")
public class EmployeeProfileManagementApplication {

    public static void main(String[] args) {
        SpringApplication.run(EmployeeProfileManagementApplication.class, args);
    }
}
