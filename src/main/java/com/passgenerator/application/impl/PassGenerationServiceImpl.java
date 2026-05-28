package com.passgenerator.application.impl;

import com.passgenerator.application.PassGenerationService;
import com.passgenerator.domain.Pass;
import org.springframework.beans.factory.annotation.Value;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;


public class PassGenerationServiceImpl implements PassGenerationService {

    private final Map<String, List<Pass>> batchPassesMap;
    private final Map<String, Integer> batchProgressMap;
    private final Long genPassDuration;
    private final PassGeneratorAsyncProcessor asyncProcessor;

    public PassGenerationServiceImpl(
            @Value("${generate-random-path.duration}") Long genPassDuration,
            PassGeneratorAsyncProcessor asyncProcessor) {
        this.genPassDuration = genPassDuration;
        this.batchPassesMap = new ConcurrentHashMap<>();
        this.batchProgressMap = new ConcurrentHashMap<>();
        this.asyncProcessor = asyncProcessor;
    }

    @Override
    public String submitBatchGeneration(int numberOfPasses) {
        String batchId = UUID.randomUUID().toString();
        batchProgressMap.put(batchId, 0);
        batchPassesMap.put(batchId, new ArrayList<>());

        // Delegate to the async processor service
        asyncProcessor.processPassesAsync(batchId, numberOfPasses, batchPassesMap, batchProgressMap, genPassDuration);

        return batchId;
    }
    @Override
    public List<Pass> getGeneratedPasses(String batchId) {
        return batchPassesMap.getOrDefault(batchId, Collections.emptyList());
    }

    @Override
    public List<Pass> findPassesByAttributes(String firstName, String lastName, LocalDateTime birthDate) {
        return batchPassesMap.values().stream()
                .flatMap(List::stream)
                .filter(pass -> (firstName == null || firstName.equals(pass.getFirstName()))
                        && (lastName == null || lastName.equals(pass.getLastName()))
                        && (birthDate == null || isSameDay(birthDate, pass.getBirthDate())))
                .toList();
    }

    @Override
    public Pass findPassByAttributes(String firstName, String lastName, LocalDateTime birthDate) {
        // Pour maintenir la compatibilité ascendante
        return findPassesByAttributes(firstName, lastName, birthDate)
                .stream()
                .findFirst()
                .orElse(null);
    }

    private boolean isSameDay(LocalDateTime date1, LocalDateTime date2) {
        return date1.toLocalDate().equals(date2.toLocalDate());
    }

    @Override
    public double getBatchProgress(String batchId) {
        return batchProgressMap.getOrDefault(batchId, 0);
    }
}
