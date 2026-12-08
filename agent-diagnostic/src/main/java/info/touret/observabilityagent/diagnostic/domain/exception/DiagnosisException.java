package info.touret.observabilityagent.diagnostic.domain.exception;

/**
 * Domain exception thrown when Root Cause Analysis or diagnostic orchestration fails.
 */
public class DiagnosisException extends RuntimeException {

    /**
     * Constructs a new DiagnosisException with the specified detail message.
     *
     * @param message detail explanation
     */
    public DiagnosisException(String message) {
        super(message);
    }

    /**
     * Constructs a new DiagnosisException with the specified detail message and root cause.
     *
     * @param message detail explanation
     * @param cause original root cause
     */
    public DiagnosisException(String message, Throwable cause) {
        super(message, cause);
    }
}
