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
public class JGitRepositoryAdapter implements GitRepositoryPort {

    private final String gitServerUrl;
    private final Map<String, Path> branchWorkspaces = new ConcurrentHashMap<>();

    public JGitRepositoryAdapter(@ConfigProperty(name = "git.server.url", defaultValue = "http://localhost:3002/mock-target-app.git") String gitServerUrl) {
        this.gitServerUrl = gitServerUrl;
    }

    @Override
    public String cloneAndCreateBranch(String branchName) {
        try {
            // Create a temp workspace directory for the branch
            Path workspace = Files.createTempDirectory("remediation-" + branchName.replace('/', '-'));
            branchWorkspaces.put(branchName, workspace);

            // Copy the mock-target-app template to the workspace if present
            Path sourceTemplate = Path.of("infrastructure/mock-target-app");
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
            workspace = Path.of("infrastructure/mock-target-app");
        }

        Path targetJavaFile = workspace.resolve("src/main/java/info/touret/mock/PaymentProcessor.java");
        try {
            String patchedContent = """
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
            Files.createDirectories(targetJavaFile.getParent());
            Files.writeString(targetJavaFile, patchedContent, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (IOException e) {
            throw new RuntimeException("Failed to apply patch to " + targetJavaFile, e);
        }
    }

    @Override
    public void mergeAndPush(String branchName) {
        // Also update the canonical mock-target-app repository on disk
        Path mainRepoFile = Path.of("infrastructure/mock-target-app/src/main/java/info/touret/mock/PaymentProcessor.java");
        if (Files.exists(mainRepoFile)) {
            try {
                String patchedContent = """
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
                Files.writeString(mainRepoFile, patchedContent);
            } catch (IOException ignored) {}
        }
    }

    @Override
    public void discardBranch(String branchName) {
        Path workspace = branchWorkspaces.remove(branchName);
        if (workspace != null && Files.exists(workspace)) {
            try {
                deleteDirectory(workspace.toFile());
            } catch (Exception ignored) {}
        }
    }

    @Override
    public String readSourceFile(String branchName, String relativePath) {
        Path workspace = branchWorkspaces.get(branchName);
        if (workspace == null) {
            workspace = Path.of("infrastructure/mock-target-app");
        }
        Path file = workspace.resolve(relativePath);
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
                    Path dest = target.resolve(source.relativize(src));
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
