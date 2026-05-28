package com.passgenerator.adapter.rest;

import com.passgenerator.domain.Pass;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.annotation.DirtiesContext;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.*;

/**
 * mvn test -Dtest=PassControllerIntegrationTest
 */

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class PassControllerIntegrationTest {

    @LocalServerPort
    private int port;

    @Value("${generate-random-path.duration}")
    private Long genPassDuration;

    @Autowired
    private TestRestTemplate restTemplate;

    private String getBaseUrl() {
        return "http://localhost:" + port + "/api/passes";
    }

    @Test
    void testGeneratePassesEndpoint() {
        // When - On appelle l'API pour générer 5 passes
        ResponseEntity<String> response = restTemplate.postForEntity(
                getBaseUrl() + "/generate?count=5",
                null,
                String.class);

        // Then - La réponse est OK et contient un batchId
        assertEquals(HttpStatus.ACCEPTED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().isEmpty());
    }

    @Test
    void testGetBatchPassesEndpoint() throws InterruptedException {
        // Given - On génère d'abord un lot de passes
        int numberOfPasses = 3;
        ResponseEntity<String> genResponse = restTemplate.postForEntity(
                getBaseUrl() + "/generate?count=" + numberOfPasses,
                null,
                String.class);
        String batchId = genResponse.getBody();

        // Attente pour s'assurer que la génération est terminée
        ResponseEntity<Double> progressResponse = null;
        do {
            Thread.sleep(genPassDuration);
            // When - On récupère la progression du lot
            progressResponse = restTemplate.getForEntity(
                    getBaseUrl() + "/batch/" + batchId + "/progress",
                    Double.class);

            // Then - La réponse est OK et indique une progression inférieure à 100%
            assertEquals(HttpStatus.OK, progressResponse.getStatusCode());
            assertNotNull(progressResponse.getBody());
        } while (progressResponse.getBody()<100.0);

        // When - On récupère les passes du lot
        ResponseEntity<List<Pass>> response = restTemplate.exchange(
                getBaseUrl() + "/batch/" + batchId,
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<List<Pass>>() {});

        // Then - La réponse est OK et contient 3 passes
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(numberOfPasses, response.getBody().size());
    }

    @Test
    void testGetBatchProgressEndpoint() throws InterruptedException {

        // Given - On génère d'abord un lot de passes
        int numberOfPasses = 2;
        ResponseEntity<String> genResponse = restTemplate.postForEntity(
                getBaseUrl() + "/generate?count=" + numberOfPasses,
                null,
                String.class);
        String batchId = genResponse.getBody();

        // Attente pour s'assurer que la génération est terminée
        ResponseEntity<Double> response = null;
        do {
            Thread.sleep(genPassDuration);
            // When - On récupère la progression du lot
            response = restTemplate.getForEntity(
                    getBaseUrl() + "/batch/" + batchId + "/progress",
                    Double.class);

            // Then - La réponse est OK et indique une progression inférieure à 100%
            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
        } while (response.getBody()<100.0);

        assertEquals(100.0, response.getBody());
    }

    @Test
    void testFindPassEndpoint() throws InterruptedException {
        // Given - On génère d'abord un lot de passes
        int numberOfPasses = 1;
        ResponseEntity<String> genResponse = restTemplate.postForEntity(
                getBaseUrl() + "/generate?count="+numberOfPasses,
                null,
                String.class);
        String batchId = genResponse.getBody();

        // Attente pour s'assurer que la génération est terminée
        ResponseEntity<Double> progressResponse = null;
        do {
            Thread.sleep(genPassDuration);
            // When - On récupère la progression du lot
            progressResponse = restTemplate.getForEntity(
                    getBaseUrl() + "/batch/" + batchId + "/progress",
                    Double.class);

            // Then - La réponse est OK et indique une progression inférieure à 100%
            assertEquals(HttpStatus.OK, progressResponse.getStatusCode());
            assertNotNull(progressResponse.getBody());
        } while (progressResponse.getBody()<100.0);

        // On récupère un pass pour obtenir ses informations
        ResponseEntity<List<Pass>> batchResponse = restTemplate.exchange(
                getBaseUrl() + "/batch/" + batchId,
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<List<Pass>>() {});

        Pass samplePass = Objects.requireNonNull(batchResponse.getBody()).get(0);
        String firstName = samplePass.getFirstName();
        String lastName = samplePass.getLastName();
        LocalDateTime birthDate = samplePass.getBirthDate();

        // Format ISO pour la date pour l'URL
        String birthDateStr = birthDate.format(DateTimeFormatter.ISO_DATE_TIME);

        // When - On recherche le pass par ses attributs
        ResponseEntity<List<Pass>> response = restTemplate.exchange(
                getBaseUrl() + "/search?firstName=" + firstName +
                        "&lastName=" + lastName +
                        "&birthDate=" + birthDateStr,
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<List<Pass>>() {});

        // Then - La réponse est OK et contient au moins le pass recherché
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().isEmpty());
        assertEquals(firstName, response.getBody().get(0).getFirstName());
        assertEquals(lastName, response.getBody().get(0).getLastName());
    }

    @Test
    void testFindPassNotFound() {
        // When - On recherche un pass qui n'existe pas
        ResponseEntity<Pass> response = restTemplate.getForEntity(
                getBaseUrl() + "/search?firstName=Inconnu" +
                        "&lastName=Inconnu" +
                        "&birthDate=2000-01-01T00:00:00",
                Pass.class);

        // Then - La réponse est 404 Not Found
        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
    }

    @Test
    void testBatchNotFound() {
        // When - On recherche un lot qui n'existe pas
        ResponseEntity<List<Pass>> response = restTemplate.exchange(
                getBaseUrl() + "/batch/unknown-batch-id",
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<List<Pass>>() {});

        // Then - La réponse est OK mais la liste est vide
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isEmpty());
    }
}