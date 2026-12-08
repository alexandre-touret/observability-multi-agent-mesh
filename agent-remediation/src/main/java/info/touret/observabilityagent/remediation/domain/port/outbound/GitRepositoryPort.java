package info.touret.observabilityagent.remediation.domain.port.outbound;

/**
 * Outbound port (SPI) for Git repository operations.
 */
public interface GitRepositoryPort {

    String cloneAndCreateBranch(String branchName);

    void applyPatchAndCommit(String branchName, String diff, String commitMessage);

    void mergeAndPush(String branchName);

    void discardBranch(String branchName);

    String readSourceFile(String branchName, String relativePath);
}
