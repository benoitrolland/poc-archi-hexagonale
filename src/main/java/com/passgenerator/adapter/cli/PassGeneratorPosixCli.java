package com.passgenerator.adapter.cli;

import com.passgenerator.application.PassGenerationService;
import com.passgenerator.domain.Pass;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.stereotype.Component;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.io.File;
import java.io.FileOutputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.Callable;

@Component
@ConditionalOnExpression("'${app.cli.enabled}' == 'true' and '${app.cli.kind}' == 'posix'")
//@ConditionalOnProperty(name = "app.cli.enabled", havingValue = "true")
public class PassGeneratorPosixCli implements CommandLineRunner {

    private final PassGenerationService passService;
    private final ConfigurableApplicationContext context;
    private static final DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Autowired
    public PassGeneratorPosixCli(PassGenerationService passService, ConfigurableApplicationContext context) {
        this.passService = passService;
        this.context = context;
    }

    @Override
    public void run(String... args) {
        CommandLine commandLine = new CommandLine(new MainCommand());

        // Register subcommands
        GenerateCommand generateCmd = new GenerateCommand();
        generateCmd.passService = this.passService;

        SearchCommand searchCmd = new SearchCommand();
        searchCmd.passService = this.passService;

        BatchCommand batchCmd = new BatchCommand();
        batchCmd.passService = this.passService;

        ExportCommand exportCmd = new ExportCommand();
        exportCmd.passService = this.passService;

        commandLine.addSubcommand("generate", generateCmd)
                .addSubcommand("search", searchCmd)
                .addSubcommand("batch", batchCmd)
                .addSubcommand("export", exportCmd);

        // If no args were provided, show help and exit
        if (args.length == 0) {
            commandLine.usage(System.out);
            context.close();
            return;
        }

        commandLine.execute(args);

        // exit the application
        context.close();
    }

    @Command(name = "pass-generator",
            description = "Pass Generator - Command Line Tool",
            mixinStandardHelpOptions = true)
    static class MainCommand implements Callable<Integer> {
        @Override
        public Integer call() {
            System.out.println("Pass Generator CLI - Use with a subcommand");
            return CommandLine.ExitCode.USAGE;
        }
    }

    @Command(name = "generate",
            description = "Generate passes in a batch",
            mixinStandardHelpOptions = true)
    static class GenerateCommand implements Callable<Integer> {
        PassGenerationService passService;

        @Parameters(index = "0", description = "Number of passes to generate")
        private int count;

        @Override
        public Integer call() {
            try {
                String batchId = passService.submitBatchGeneration(count);
                System.out.println("Batch generation started successfully!");
                System.out.println("Batch ID: " + batchId);
                System.out.println("Use this ID to check progress or retrieve passes.");
                return 0;
            } catch (Exception e) {
                System.err.println("Error generating passes: " + e.getMessage());
                return 1;
            }
        }
    }

    @Command(name = "search",
            description = "Search for passes by attributes",
            mixinStandardHelpOptions = true)
    static class SearchCommand implements Callable<Integer> {
        PassGenerationService passService;

        @Option(names = {"-f", "--first-name"}, description = "First name")
        private String firstName;

        @Option(names = {"-l", "--last-name"}, description = "Last name")
        private String lastName;

        @Option(names = {"-b", "--birth-date"}, description = "Birth date (YYYY-MM-DD)")
        private String birthDateStr;

        @Option(names = {"-c", "--compact"}, description = "Display compact output")
        private boolean compact = false;

        @Override
        public Integer call() {
            if (firstName == null && lastName == null && birthDateStr == null) {
                System.err.println("At least one search parameter must be provided");
                return CommandLine.ExitCode.USAGE;
            }

            LocalDateTime birthDate = null;
            if (birthDateStr != null) {
                try {
                    birthDate = LocalDateTime.parse(birthDateStr + "T00:00:00");
                } catch (Exception e) {
                    System.err.println("Invalid date format. Use YYYY-MM-DD");
                    return 1;
                }
            }

            List<Pass> passes = passService.findPassesByAttributes(firstName, lastName, birthDate);

            if (passes.isEmpty()) {
                System.out.println("No passes found matching the criteria.");
                return 1;
            }

            System.out.println("Found " + passes.size() + " matching passes:");
            passes.forEach(pass -> printPassDetails(pass, compact));
            return 0;
        }

        private void printPassDetails(Pass pass, boolean compact) {
            if (compact) {
                System.out.printf("%s %s (%s)%n",
                        pass.getFirstName(),
                        pass.getLastName(),
                        pass.getBirthDate().format(dateFormatter));
            } else {
                System.out.println("\n---------------------------");
                System.out.println("First Name: " + pass.getFirstName());
                System.out.println("Last Name: " + pass.getLastName());
                System.out.println("Birth Date: " + pass.getBirthDate().format(dateFormatter));
                System.out.println("VIP Status: " + (pass.isVipStatus() ? "Yes" : "No"));
                System.out.println("Request Date: " + pass.getRequestDate());
                System.out.println("Generation Date: " + pass.getGenerationDate());
                System.out.println("QR Code: [" + pass.getQrCode().length + " bytes]");
                System.out.println("---------------------------");
            }
        }
    }

    @Command(name = "batch",
            description = "Batch operations - check progress or list passes",
            mixinStandardHelpOptions = true)
    static class BatchCommand implements Callable<Integer> {
        PassGenerationService passService;

        @Option(names = {"-i", "--id"}, required = true, description = "Batch ID")
        private String batchId;

        @Option(names = {"-p", "--progress"}, description = "Check batch progress")
        private boolean checkProgress;

        @Option(names = {"-l", "--list"}, description = "List passes in batch")
        private boolean listPasses;

        @Option(names = {"-c", "--compact"}, description = "Display compact output")
        private boolean compact = false;

        @Override
        public Integer call() {
            if (!checkProgress && !listPasses) {
                System.err.println("Please specify either --progress or --list");
                return CommandLine.ExitCode.USAGE;
            }

            if (checkProgress) {
                double progress = passService.getBatchProgress(batchId);
                System.out.printf("Batch Progress: %.2f%%%n", progress);
                return 0;
            }

            List<Pass> passes = passService.getGeneratedPasses(batchId);
            if (passes.isEmpty()) {
                System.out.println("No passes found in batch.");
                return 1;
            }

            System.out.println("Found " + passes.size() + " passes in batch:");
            passes.forEach(pass -> printPassDetails(pass, compact));
            return 0;

        }

        private void printPassDetails(Pass pass, boolean compact) {
            if (compact) {
                System.out.printf("%s %s (%s)%n",
                        pass.getFirstName(),
                        pass.getLastName(),
                        pass.getBirthDate().format(dateFormatter));
            } else {
                System.out.println("\n---------------------------");
                System.out.println("First Name: " + pass.getFirstName());
                System.out.println("Last Name: " + pass.getLastName());
                System.out.println("Birth Date: " + pass.getBirthDate().format(dateFormatter));
                System.out.println("VIP Status: " + (pass.isVipStatus() ? "Yes" : "No"));
                System.out.println("---------------------------");
            }
        }
    }

    @Command(name = "export",
            description = "Export a pass QR code to a file",
            mixinStandardHelpOptions = true)
    static class ExportCommand implements Callable<Integer> {
        PassGenerationService passService;

        @Option(names = {"-f", "--first-name"}, required = true, description = "First name")
        private String firstName;

        @Option(names = {"-l", "--last-name"}, required = true, description = "Last name")
        private String lastName;

        @Option(names = {"-b", "--birth-date"}, required = true, description = "Birth date (YYYY-MM-DD)")
        private String birthDateStr;

        @Option(names = {"-o", "--output"}, description = "Output file path (default: firstName_lastName_qr.png)")
        private String outputPath;

        @Override
        public Integer call() {
            LocalDateTime birthDate;
            try {
                birthDate = LocalDateTime.parse(birthDateStr + "T00:00:00");
            } catch (Exception e) {
                System.err.println("Invalid date format. Use YYYY-MM-DD");
                return 1;
            }

            Pass pass = passService.findPassByAttributes(firstName, lastName, birthDate);

            if (pass == null) {
                System.err.println("No pass found matching the criteria.");
                return 1;
            }

            String fileName = outputPath;
            if (fileName == null) {
                fileName = firstName + "_" + lastName + "_qr.png";
            }

            try (FileOutputStream fos = new FileOutputStream(new File(fileName))) {
                fos.write(pass.getQrCode());
                System.out.println("QR Code exported successfully: " + fileName);
                return 0;
            } catch (Exception e) {
                System.err.println("Error exporting QR code: " + e.getMessage());
                return 1;
            }
        }
    }
}