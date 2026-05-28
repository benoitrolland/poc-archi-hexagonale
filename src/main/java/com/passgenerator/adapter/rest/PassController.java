package com.passgenerator.adapter.rest;

import com.passgenerator.application.PassGenerationService;
import com.passgenerator.domain.Pass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/passes")
//@ConditionalOnExpression("'${app.cli.enabled}' == 'false'")
@ConditionalOnProperty(name = "app.cli.enabled", havingValue = "false", matchIfMissing = true)
public class PassController {

    private final PassGenerationService passService;

    public PassController(PassGenerationService passService) {
        this.passService = passService;
    }

    @PostMapping("/generate")
    public ResponseEntity<String> generatePasses(@RequestParam int count) {
        String batchId = passService.submitBatchGeneration(count);
        return ResponseEntity.accepted().body(batchId);
    }

    @GetMapping("/batch/{batchId}")
    public ResponseEntity<List<Pass>> getBatchPasses(@PathVariable String batchId) {
        return ResponseEntity.ok(passService.getGeneratedPasses(batchId));
    }

    @GetMapping("/batch/{batchId}/progress")
    public ResponseEntity<Double> getBatchProgress(@PathVariable String batchId) {
        return ResponseEntity.ok(passService.getBatchProgress(batchId));
    }

    @GetMapping("/search")
    public ResponseEntity<List<Pass>> findPasses(
            @RequestParam(required = false) String firstName,
            @RequestParam(required = false) String lastName,
            @RequestParam(required = false) LocalDateTime birthDate) {

        // Vérifier si au moins un paramètre est fourni
        if (firstName == null && lastName == null && birthDate == null) {
            return ResponseEntity.badRequest().build();
        }

        List<Pass> passes = passService.findPassesByAttributes(firstName, lastName, birthDate);
        return passes.isEmpty() ? ResponseEntity.notFound().build() : ResponseEntity.ok(passes);
    }

    // Pour maintenir la compatibilité avec les clients existants
    @GetMapping("/search/single")
    public ResponseEntity<Pass> findSinglePass(
            @RequestParam String firstName,
            @RequestParam String lastName,
            @RequestParam LocalDateTime birthDate) {
        Pass pass = passService.findPassByAttributes(firstName, lastName, birthDate);
        return pass != null ? ResponseEntity.ok(pass) : ResponseEntity.notFound().build();
    }

}