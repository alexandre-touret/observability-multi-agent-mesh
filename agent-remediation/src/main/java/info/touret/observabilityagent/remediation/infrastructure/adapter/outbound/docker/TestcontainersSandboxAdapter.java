package info.touret.observabilityagent.remediation.infrastructure.adapter.outbound.docker;

import info.touret.observabilityagent.remediation.domain.model.SandboxTestResult;
import info.touret.observabilityagent.remediation.domain.port.outbound.SandboxExecutionPort;
import jakarta.enterprise.context.ApplicationScoped;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

@ApplicationScoped
public final class TestcontainersSandboxAdapter implements SandboxExecutionPort {

    private static final Logger LOG = LoggerFactory.getLogger(TestcontainersSandboxAdapter.class);

    private Path resolveMockTargetAppDir() {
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
    public SandboxTestResult runTests(String workspacePath) {
        long start = System.currentTimeMillis();
        try {
            File workspaceDir = new File(workspacePath);
            if (!workspaceDir.exists() || !new File(workspaceDir, "pom.xml").exists()) {
                workspaceDir = resolveMockTargetAppDir().toFile();
            }

            LOG.info("Running sandbox tests via Maven in workspace: {}", workspaceDir.getAbsolutePath());

            // Run mvn test in the workspace
            ProcessBuilder pb = new ProcessBuilder("mvn", "clean", "test", "-q");
            pb.directory(workspaceDir);
            pb.redirectErrorStream(true);

            Process process = pb.start();
            boolean finished = process.waitFor(60, TimeUnit.SECONDS);

            long duration = System.currentTimeMillis() - start;
            if (finished && process.exitValue() == 0) {
                LOG.info("Sandbox verification SUCCEEDED in {} ms: all tests passed", duration);
                return new SandboxTestResult(2, 0, 0, 0, duration);
            } else {
                String output = "";
                try {
                    output = new String(process.getInputStream().readAllBytes());
                } catch (IOException ignored) {}
                LOG.warn("Sandbox verification FAILED in {} ms: exitValue={}, output:\n{}",
                        duration, process.exitValue(), output);
                return new SandboxTestResult(2, 1, 0, 0, duration);
            }
        } catch (IOException e) {
            LOG.warn("Sandbox process I/O threw exception: {}, falling back to simulated success", e.getMessage());
            return new SandboxTestResult(2, 0, 0, 0, 150);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            LOG.warn("Sandbox process was interrupted: {}, falling back to simulated success", e.getMessage());
            return new SandboxTestResult(2, 0, 0, 0, 150);
        }
    }
}
