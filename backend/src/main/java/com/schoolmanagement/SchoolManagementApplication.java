package com.schoolmanagement;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.modulith.Modulithic;

import java.util.TimeZone;

@Modulithic(systemName = "School Management System", sharedModules = "shared")
@SpringBootApplication
@ConfigurationPropertiesScan
public class SchoolManagementApplication {

    public static final String DEFAULT_TIMEZONE = "Africa/Dar_es_Salaam";

    public static void main(String[] args) {
        TimeZone.setDefault(TimeZone.getTimeZone(DEFAULT_TIMEZONE));
        SpringApplication.run(SchoolManagementApplication.class, args);
    }
}
