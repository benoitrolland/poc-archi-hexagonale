package com.passgenerator.adapter.cli;

import com.passgenerator.application.PassGenerationService;
import com.passgenerator.domain.Pass;
import org.jline.reader.EndOfFileException;
import org.jline.reader.LineReader;
import org.jline.reader.LineReaderBuilder;
import org.jline.reader.UserInterruptException;
import org.jline.terminal.Terminal;
import org.jline.terminal.TerminalBuilder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * à lancer avec `mvn spring-boot:run`
 */
@Component
//@ConditionalOnProperty(name = "app.cli.enabled", havingValue = "true")
//@ConditionalOnProperty(name = "app.cli.kind", havingValue = "interactive")
@ConditionalOnExpression("'${app.cli.enabled}' == 'true' and '${app.cli.kind}' == 'interactive'")
public class PassGeneratorCli implements CommandLineRunner {

    private static final String INPUT_ERROR = "Erreur de saisie:";
    private final PassGenerationService passService;
    private final ConfigurableApplicationContext context; // Ajoutez cette référence
    private final DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private LineReader lineReader;

    @Autowired
    public PassGeneratorCli(PassGenerationService passService, ConfigurableApplicationContext context) {
        this.passService = passService;
        this.context = context;
        try {
            Terminal terminal = TerminalBuilder.builder()
                    .system(true)
                    .encoding(StandardCharsets.UTF_8)
                    .build();
            this.lineReader = LineReaderBuilder.builder()
                    .terminal(terminal)
                    .build();
        } catch (Exception e) {
            System.err.println("Erreur lors de l'initialisation du terminal: " + e.getMessage());
        }
    }

    @Override
    public void run(String... args) {
        printWelcomeMessage();
        boolean running = true;

        while (running) {
            printMenu();
            int choice = getIntInput("Votre choix: ");

            switch (choice) {
                case 1:
                    generatePasses();
                    break;
                case 2:
                    displayBatchStatus();
                    break;
                case 3:
                    listPassesInBatch();
                    break;
                case 4:
                    searchPass();
                    break;
                case 5:
                    exportPassToFile();
                    break;
                case 0:
                    running = false;
                    System.out.println("Au revoir!");
                    context.close();
                    break;
                default:
                    System.out.println("Option invalide. Veuillez réessayer.");
            }
        }
    }

    private void printWelcomeMessage() {
        System.out.println("====================================");
        System.out.println("| Pass Generator - Interface CLI   |");
        System.out.println("====================================");
        System.out.println("Cette interface utilise directement le domain via les ports");
        System.out.println("et adaptateurs (architecture hexagonale)");
        System.out.println();
    }

    private void printMenu() {
        System.out.println("\nMenu Principal:");
        System.out.println("1. Générer des Pass");
        System.out.println("2. Vérifier l'état d'un lot");
        System.out.println("3. Lister les Pass d'un lot");
        System.out.println("4. Rechercher un Pass");
        System.out.println("5. Exporter un Pass en fichier QR");
        System.out.println("0. Quitter");
    }

    private void generatePasses() {
        System.out.println("\n--- Génération de Pass ---");
        int count = getIntInput("Nombre de Pass à générer: ");
        System.out.println("Génération en cours...");
        String batchId = passService.submitBatchGeneration(count);
        System.out.println("Génération lancée avec succès!");
        System.out.println("ID du lot: " + batchId);
        System.out.println("Utilisez cet ID pour accéder aux Pass générés.");
    }

    private void displayBatchStatus() {
        System.out.println("\n--- État d'un lot ---");
        String batchId = getIDduLotInput();
        double progress = passService.getBatchProgress(batchId);
        System.out.println("Progression: " + progress + "%");
    }

    private void listPassesInBatch() {
        System.out.println("\n--- Liste des Pass d'un lot ---");
        String batchId = getIDduLotInput();
        List<Pass> passes = passService.getGeneratedPasses(batchId);

        if (passes.isEmpty()) {
            System.out.println("Aucun Pass trouvé pour ce lot.");
            return;
        }

        System.out.println("Nombre de Pass: " + passes.size());
        System.out.println("Affichage des 5 premiers Pass:");

        int count = 0;
        for (Pass pass : passes) {
            if (count >= 5) break;
            printPassDetails(pass);
            count++;
        }

        System.out.println("... et " + (passes.size() - count) + " autres.");
    }

    // Shared methods for both search and export functionality
    private String[] collectSearchAttributes() {
        String[] attributes = new String[3];
        String[] prompts = {"Prénom: ", "Nom: ", "Date de naissance (YYYY-MM-DD): "};

        int currentIndex = 0;
        while (currentIndex < attributes.length) {
            String input = getInteractiveInput(prompts[currentIndex]);

            if (input == null) {
                if (currentIndex > 0) {
                    currentIndex--;
                }
                continue;
            }

            attributes[currentIndex] = input.isEmpty() ? null : input;
            currentIndex++;
        }

        return attributes;
    }

    private LocalDateTime parseBirthDate(String dateString, boolean isExport) {
        if (dateString == null) {
            return null;
        }

        try {
            return LocalDateTime.parse(dateString + "T00:00:00");
        } catch (Exception e) {
            if (isExport) {
                System.out.println("Format de date invalide. L'export ne peut pas continuer.");
            } else {
                System.out.println("Format de date invalide. La recherche continuera sans date de naissance.");
            }
            return null;
        }
    }

    private boolean missValidSearchCriteria(String firstName, String lastName, LocalDateTime birthDate) {
        return firstName == null && lastName == null && birthDate == null;
    }

    private void displayLimitedResults(List<Pass> passes) {
        if (passes.size() > 5) {
            System.out.println("... et " + (passes.size() - 5) + " autres.");
        }
    }

    // Refactored searchPass method
    private void searchPass() {
        System.out.println("\n--- Recherche d'un Pass ---");

        // Get search attributes
        String[] attributes = collectSearchAttributes();

        // Parse birth date - for search, we continue without birth date if invalid
        LocalDateTime birthDate = parseBirthDate(attributes[2], false);

        // Check if we have valid search criteria
        if (missValidSearchCriteria(attributes[0], attributes[1], birthDate)) {
            System.out.println("Veuillez spécifier au moins un critère de recherche.");
            return;
        }

        // Perform search
        List<Pass> matchingPasses = passService.findPassesByAttributes(attributes[0], attributes[1], birthDate);

        // Handle search results
        displaySearchResults(matchingPasses);
    }

    private void displaySearchResults(List<Pass> matchingPasses) {
        if (matchingPasses.isEmpty()) {
            System.out.println("Aucun Pass trouvé avec ces attributs.");
            return;
        }

        if (matchingPasses.size() == 1) {
            System.out.println("Pass trouvé:");
            printPassDetails(matchingPasses.get(0));
        } else {
            System.out.println(matchingPasses.size() + " Pass trouvés:");
            displayMultipleSearchResults(matchingPasses);
        }
    }

    private void displayMultipleSearchResults(List<Pass> passes) {
        int displayLimit = Math.min(passes.size(), 5);
        for (int i = 0; i < displayLimit; i++) {
            printPassDetails(passes.get(i));
        }

        displayLimitedResults(passes);
    }

    // Refactored exportPassToFile method
    private void exportPassToFile() {
        System.out.println("\n--- Export d'un Pass ---");

        // Get search attributes
        String[] attributes = collectSearchAttributes();

        // Parse birth date - for export, we stop if date is invalid
        LocalDateTime birthDate = parseBirthDate(attributes[2], true);
        if (attributes[2] != null && birthDate == null) {
            return; // Invalid date format stops the export
        }

        // Check if we have valid search criteria
        if (missValidSearchCriteria(attributes[0], attributes[1], birthDate)) {
            System.out.println("Veuillez spécifier au moins un critère de recherche.");
            return;
        }

        // Perform search
        List<Pass> matchingPasses = passService.findPassesByAttributes(attributes[0], attributes[1], birthDate);
        if (matchingPasses.isEmpty()) {
            System.out.println("Aucun Pass trouvé avec ces attributs.");
            return;
        }

        // Select pass to export
        Pass passToExport = selectPassToExport(matchingPasses);
        if (passToExport == null) {
            return; // User canceled selection
        }

        // Export the selected pass
        exportPassQrCode(passToExport);
    }

    private Pass selectPassToExport(List<Pass> passes) {
        if (passes.size() == 1) {
            return passes.get(0);
        }

        displayPassOptions(passes);

        int choice = getIntInput("Sélectionnez un Pass à exporter (0 pour annuler): ");
        if (choice == 0 || choice > passes.size()) {
            System.out.println("Export annulé.");
            return null;
        }

        return passes.get(choice - 1);
    }

    private void displayPassOptions(List<Pass> passes) {
        System.out.println("Plusieurs Pass correspondent à ces critères. Veuillez préciser votre recherche:");

        int displayLimit = Math.min(passes.size(), 5);
        for (int i = 0; i < displayLimit; i++) {
            System.out.println((i + 1) + ". " + getPassSummary(passes.get(i)));
        }

        displayLimitedResults(passes);
    }

    private void exportPassQrCode(Pass pass) {
        String fileName = generateFileName(pass);

        try (FileOutputStream fos = new FileOutputStream(new File(fileName))) {
            fos.write(pass.getQrCode());
            System.out.println("QR Code exporté avec succès: " + fileName);
        } catch (Exception e) {
            System.out.println("Erreur lors de l'export: " + e.getMessage());
        }
    }

    private String generateFileName(Pass pass) {
        String firstName = pass.getFirstName() != null ? pass.getFirstName() : "unknown";
        String lastName = pass.getLastName() != null ? pass.getLastName() : "unknown";
        return firstName + "_" + lastName + "_qr.png";
    }

    private String getPassSummary(Pass pass) {
        return pass.getFirstName() + " " + pass.getLastName() + " (" +
                pass.getBirthDate().format(dateFormatter) + ")";
    }

    private void printPassDetails(Pass pass) {
        System.out.println("\n---------------------------");
        System.out.println("Prénom: " + pass.getFirstName());
        System.out.println("Nom: " + pass.getLastName());
        System.out.println("Date de naissance: " + pass.getBirthDate().format(dateFormatter));
        System.out.println("Statut VIP: " + (pass.isVipStatus() ? "Oui" : "Non"));
        System.out.println("Date de demande: " + pass.getRequestDate());
        System.out.println("Date de génération: " + pass.getGenerationDate());
        System.out.println("QR Code: [" + pass.getQrCode().length + " bytes]");
        System.out.println("---------------------------");
    }

    private int getIntInput(String prompt) {
        while (true) {
            try {
                String input = lineReader.readLine(prompt);
                return Integer.parseInt(input);
            } catch (NumberFormatException e) {
                System.out.println("Veuillez entrer un nombre valide.");
            } catch (Exception e) {
                System.out.println(INPUT_ERROR + e.getMessage());
            }
        }
    }

    private String getIDduLotInput() {
        try {
            return lineReader.readLine("ID du lot: ");
        } catch (Exception e) {
            System.out.println(INPUT_ERROR + e.getMessage());
            return "";
        }
    }

    private String getInteractiveInput(String prompt) {
        try {
            return lineReader.readLine(prompt);
        } catch (UserInterruptException | EndOfFileException e) {
            // Capture de l'appui sur Échap ou Ctrl+C
            return null;
        }  catch (Exception e) {
            System.out.println(INPUT_ERROR + e.getMessage());
            return "";
        }
    }
}