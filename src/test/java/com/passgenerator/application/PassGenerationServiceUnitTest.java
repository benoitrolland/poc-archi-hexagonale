package com.passgenerator.application;

import com.passgenerator.application.impl.PassGenerationServiceImpl;
import com.passgenerator.application.impl.PassGeneratorAsyncProcessor;
import com.passgenerator.domain.Pass;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class PassGenerationServiceUnitTest {

    @Value("${generate-random-path.duration}")
    private Long genPassDuration;

    private PassGenerationServiceImpl passService;

    @Autowired
    private PassGeneratorAsyncProcessor asyncProcessor;

    @BeforeEach
    void setUp() {
        // Create the service with proper construction
        passService = new PassGenerationServiceImpl(genPassDuration,asyncProcessor); // Using test duration value
    }
    @Test
    void testSingleCallGeneration() throws Exception {
        // Given
        int numberOfPasses = 5;

        // When
        String batchId = passService.submitBatchGeneration(numberOfPasses);

        // Then
        assertNotNull(batchId, "Le batchId ne devrait pas être null");

        // Wait for processing to complete
        double progress;
        do {
            Thread.sleep(genPassDuration);
            progress = passService.getBatchProgress(batchId);
        } while(progress < 100.0);

        assertEquals(100.0, passService.getBatchProgress(batchId),
                "La progression devrait être complète (100%)");

        List<Pass> passes = passService.getGeneratedPasses(batchId);
        assertEquals(numberOfPasses, passes.size(), "Le nombre de passes devrait correspondre à la demande");
    }

    @Test
    void testPassesGenerated() throws InterruptedException {
        // Given
        int numberOfPasses = 5;

        // When
        String batchId = passService.submitBatchGeneration(numberOfPasses);

        // Attente pour s'assurer que la génération est terminée
        double progress;
        do {
            Thread.sleep(genPassDuration);
            progress = passService.getBatchProgress(batchId);
        } while(progress < 100.0);

        List<Pass> generatedPasses = passService.getGeneratedPasses(batchId);

        // Then
        assertEquals(numberOfPasses, generatedPasses.size(),
                "Le nombre de pass générés devrait correspondre à la demande");

        // Vérifie que chaque pass a les attributs requis
        generatedPasses.forEach(pass -> {
            assertNotNull(pass.getFirstName(), "Le prénom ne devrait pas être null");
            assertNotNull(pass.getLastName(), "Le nom ne devrait pas être null");
            assertNotNull(pass.getBirthDate(), "La date de naissance ne devrait pas être null");
            assertNotNull(pass.getRequestDate(), "La date de demande ne devrait pas être null");
            assertNotNull(pass.getGenerationDate(), "La date de génération ne devrait pas être null");
            assertNotNull(pass.getQrCode(), "Le QR code ne devrait pas être null");
        });
    }

    @Test
    void testPassRetrieval() throws InterruptedException {
        int numberOfPasses = 5;
        // Given
        String batchId = passService.submitBatchGeneration(numberOfPasses);

        // Attente pour s'assurer que la génération est terminée
        double progress;
        do {
            Thread.sleep(genPassDuration);
            progress = passService.getBatchProgress(batchId);
        } while(progress < 100.0);

        List<Pass> generatedPasses = passService.getGeneratedPasses(batchId);
        Pass targetPass = generatedPasses.get(0);

        // When
        Pass retrievedPass = passService.findPassByAttributes(
                targetPass.getFirstName(),
                targetPass.getLastName(),
                targetPass.getBirthDate()
        );

        // Then
        assertNotNull(retrievedPass, "Le pass devrait être retrouvé");
        assertEquals(targetPass.getFirstName(), retrievedPass.getFirstName(),
                "Le prénom devrait correspondre");
        assertEquals(targetPass.getLastName(), retrievedPass.getLastName(),
                "Le nom devrait correspondre");
        assertEquals(targetPass.getBirthDate(), retrievedPass.getBirthDate(),
                "La date de naissance devrait correspondre");
    }

    @Test
    void testVipPriority() throws InterruptedException {
        // Given
        int numberOfPasses = 20; // Nombre suffisant pour avoir des VIP et non-VIP

        // When
        String batchId = passService.submitBatchGeneration(numberOfPasses);

        // Attente pour s'assurer que la génération est terminée
        double progress;
        do {
            Thread.sleep(genPassDuration);
            progress = passService.getBatchProgress(batchId);
        } while(progress < 100.0);

        List<Pass> generatedPasses = passService.getGeneratedPasses(batchId);

        // Sépare les passes en deux listes : VIP et non-VIP
        List<Pass> vipPasses = generatedPasses.stream()
                .filter(Pass::isVipStatus)
                .toList();

        List<Pass> regularPasses = generatedPasses.stream()
                .filter(pass -> !pass.isVipStatus())
                .toList();

        // Then
        assertFalse(vipPasses.isEmpty(), "Il devrait y avoir au moins un pass VIP");
        assertFalse(regularPasses.isEmpty(), "Il devrait y avoir au moins un pass non-VIP");

        // Vérifie que les passes VIP ont été générés avant les passes non-VIP
        vipPasses.forEach(vipPass ->
                regularPasses.forEach(regularPass ->
                        assertTrue(
                                vipPass.getGenerationDate().isBefore(regularPass.getGenerationDate()) ||
                                        vipPass.getGenerationDate().equals(regularPass.getGenerationDate()),
                                "Les passes VIP devraient être générés avant ou en même temps que les passes non-VIP"
                        )
                )
        );
    }

    @Test
    void testBatchProgress() throws InterruptedException {
        // Given
        int numberOfPasses = 10;

        // When
        String batchId = passService.submitBatchGeneration(numberOfPasses);
        double progress = passService.getBatchProgress(batchId);
        assertTrue(100.0 > progress,
                "La progression devrait être inférieure à 100% avant la génération terminée");

        // Attente pour s'assurer que la génération est terminée
        do {
            Thread.sleep(genPassDuration);
            progress = passService.getBatchProgress(batchId);
        } while(progress < 100.0);

        // Then
        progress = passService.getBatchProgress(batchId);
        assertEquals(100.0, progress,
                "La progression devrait être à 100% une fois la génération terminée");
    }
}