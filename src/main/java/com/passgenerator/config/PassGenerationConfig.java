package com.passgenerator.config;

import com.passgenerator.application.PassGenerationService;
import com.passgenerator.application.impl.PassGenerationServiceImpl;
import com.passgenerator.application.impl.PassGeneratorAsyncProcessor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PassGenerationConfig {

    @Bean
    public PassGenerationService passGenerationService(
            @Value("${generate-random-path.duration}") Long genPassDuration,
            PassGeneratorAsyncProcessor asyncProcessor) {
        return new PassGenerationServiceImpl(genPassDuration, asyncProcessor);
    }
}
