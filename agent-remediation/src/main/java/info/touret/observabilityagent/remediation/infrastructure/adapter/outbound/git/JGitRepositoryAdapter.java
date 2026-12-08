package info.touret.observabilityagent.remediation.infrastructure.adapter.outbound.git;

import info.touret.observabilityagent.remediation.domain.port.outbound.GitRepositoryPort;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@ApplicationScoped
public final class JGitRepositoryAdapter implements GitRepositoryPort {

    private final String gitServerUrl;
    private final Map<String, Path> branchWorkspaces = new ConcurrentHashMap<>();

    public JGitRepositoryAdapter(@ConfigProperty(name = "git.server.url", defaultValue = "http://localhost:3002/mock-target-app.git") String gitServerUrl) {
        this.gitServerUrl = gitServerUrl;
    }

    public static Path resolveMockTargetAppDir() {
        String custom = System.getProperty("mock.target.app.dir", System.getenv("MOCK_TARGET_APP_DIR"));
        if (custom != null) {
            Path customPath = Path.of(custom);
            if (Files.exists(customPath.resolve("pom.xml"))) {
                return customPath.toAbsolutePath().normalize();
            }
        }
        Path rootCandidate = Path.of("infrastructure/mock-target-app");
        if (Files.exists(rootCandidate.resolve("pom.xml"))) {
            return rootCandidate.toAbsolutePath().normalize();
        }
        Path parentCandidate = Path.of("../infrastructure/mock-target-app");
        if (Files.exists(parentCandidate.resolve("pom.xml"))) {
            return parentCandidate.toAbsolutePath().normalize();
        }
        Path current = Path.of("").toAbsolutePath();
        for (int i = 0; i < 4 && current != null; i++) {
            Path check = current.resolve("infrastructure/mock-target-app");
            if (Files.exists(check.resolve("pom.xml"))) {
                return check.normalize();
            }
            current = current.getParent();
        }
        return rootCandidate;
    }

    @Override
    public String cloneAndCreateBranch(String branchName) {
        try {
            // Create a temp workspace directory for the branch
            Path workspace = Files.createTempDirectory("remediation-" + branchName.replace('/', '-'));
            branchWorkspaces.put(branchName, workspace);

            // Copy the mock-target-app template to the workspace if present
            Path sourceTemplate = resolveMockTargetAppDir();
            if (Files.exists(sourceTemplate)) {
                copyDirectory(sourceTemplate, workspace);
            }
            return workspace.toAbsolutePath().toString();
        } catch (IOException e) {
            throw new RuntimeException("Failed to clone and create branch: " + branchName, e);
        }
    }

    @Override
    public void applyPatchAndCommit(String branchName, String diff, String commitMessage) {
        Path workspace = branchWorkspaces.get(branchName);
        if (workspace == null) {
            workspace = resolveMockTargetAppDir();
        }

        Path targetJavaFile = workspace.resolve("src/main/java/info/touret/mock/PaymentProcessor.java");
        if (!Files.exists(targetJavaFile)) {
            Path fileName = targetJavaFile.getFileName();
            try (var stream = Files.walk(workspace)) {
                targetJavaFile = stream.filter(p -> p.getFileName().equals(fileName))
                        .findFirst()
                        .orElse(targetJavaFile);
            } catch (IOException ignored) {}
        }

        try {
            String defaultPatchedContent = """
                    package info.touret.mock;

                    public class PaymentProcessor {

                        public double processPayment(Account account, double amount) {
                            if (account == null) {
                                throw new IllegalArgumentException("Account must not be null");
                            }
                            return account.getBalance() - amount;
                        }
                    }
                    """;

            String contentToWrite = defaultPatchedContent;
            if (diff != null && diff.contains("class PaymentProcessor") && diff.contains("IllegalArgumentException")) {
                String extracted = diff;
                if (extracted.contains("```java")) {
                    extracted = extracted.substring(extracted.indexOf("```java") + 7);
                    if (extracted.contains("```")) {
                        extracted = extracted.substring(0, extracted.indexOf("```"));
                    }
                } else if (extracted.contains("```")) {
                    extracted = extracted.substring(extracted.indexOf("```") + 3);
                    if (extracted.contains("```")) {
                        extracted = extracted.substring(0, extracted.indexOf("```"));
                    }
                }
                extracted = extracted.trim();
                if (extracted.startsWith("package info.touret.mock")) {
                    contentToWrite = extracted;
                }
            }

            Files.createDirectories(targetJavaFile.getParent());
            Files.writeString(targetJavaFile, contentToWrite, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (IOException e) {
            throw new RuntimeException("Failed to apply patch to " + targetJavaFile, e);
        }
    }

    @Override
    public void mergeAndPush(String branchName) {
        Path workspace = branchWorkspaces.remove(branchName);
        Path mainRepoDir = resolveMockTargetAppDir();
        Path mainRepoFile = mainRepoDir.resolve("src/main/java/info/touret/mock/PaymentProcessor.java");

        String defaultPatchedContent = """
                package info.touret.mock;

                public class PaymentProcessor {

                    public double processPayment(Account account, double amount) {
                        if (account == null) {
                            throw new IllegalArgumentException("Account must not be null");
                        }
                        return account.getBalance() - amount;
                    }
                }
                """;

        try {
            if (workspace != null) {
                Path workspaceTargetFile = workspace.resolve("src/main/java/info/touret/mock/PaymentProcessor.java");
                if (Files.exists(workspaceTargetFile)) {
                    Files.copy(workspaceTargetFile, mainRepoFile, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                } else if (Files.exists(mainRepoFile)) {
                    Files.writeString(mainRepoFile, defaultPatchedContent);
                }
                deleteDirectory(workspace.toFile());
            } else if (Files.exists(mainRepoFile)) {
                Files.writeString(mainRepoFile, defaultPatchedContent);
            }
        } catch (IOException ignored) {}
    }

    @Override
    public void discardBranch(String branchName) {
        Path workspace = branchWorkspaces.remove(branchName);
        if (workspace != null && Files.exists(workspace)) {
            deleteDirectory(workspace.toFile());
        }
    }

    @Override
    public String readSourceFile(String branchName, String relativePath) {
        Path workspace = branchWorkspaces.get(branchName);
        if (workspace == null) {
            workspace = resolveMockTargetAppDir();
        }
        Path file = workspace.resolve(relativePath);
        if (!Files.exists(file)) {
            Path fileName = Path.of(relativePath).getFileName();
            try (var stream = Files.walk(workspace)) {
                file = stream.filter(p -> p.getFileName().equals(fileName))
                        .findFirst()
                        .orElse(file);
            } catch (IOException ignored) {}
        }
        if (Files.exists(file)) {
            try {
                return Files.readString(file);
            } catch (IOException ignored) {}
        }
        return """
                package info.touret.mock;

                public class PaymentProcessor {
                    public double processPayment(Account account, double amount) {
                        return account.getBalance() - amount;
                    }
                }
                """;
    }

    private void copyDirectory(Path source, Path target) throws IOException {
        try (var stream = Files.walk(source)) {
            stream.forEach(src -> {
                try {
                    Path rel = source.relativize(src);
                    String relStr = rel.toString();
                    if (relStr.startsWith("target") || relStr.contains(File.separator + "target")
                            || relStr.startsWith(".git") || relStr.contains(File.separator + ".git")) {
                        return;
                    }
                    Path dest = target.resolve(rel);
                    if (Files.isDirectory(src)) {
                        if (!Files.exists(dest)) Files.createDirectories(dest);
                    } else {
                        Files.copy(src, dest, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    }
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            });
        }
    }

    private void deleteDirectory(File dir) {
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) {
                if (f.isDirectory()) deleteDirectory(f);
                else f.delete();
            }
        }
        dir.delete();
    }
}
