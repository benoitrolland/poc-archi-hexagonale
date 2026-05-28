package com.passgenerator;

import org.springframework.boot.Banner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class PassGeneratorApplication {
    public static void main(String[] args) {
//        SpringApplication.run(PassGeneratorApplication.class, args);

        // Get the app.cli.enabled property from the environment or use default value
        boolean isCliEnabled = Boolean.parseBoolean(
                System.getProperty("app.cli.enabled", "false"));
        if (isCliEnabled) {
            // If CLI mode is enabled, disable the web environment
            new SpringApplicationBuilder(PassGeneratorApplication.class)
                    .web(WebApplicationType.NONE)
                    .bannerMode(Banner.Mode.CONSOLE)
                    .run(args);
        } else {
            // Regular web application startup
            SpringApplication app = new SpringApplication(PassGeneratorApplication.class);
            app.setBannerMode(Banner.Mode.CONSOLE);
            app.run(args);
        }
    }
}