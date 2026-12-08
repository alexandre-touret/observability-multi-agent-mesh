package info.touret.observabilityagent.diagnostic.domain.model;

import java.util.Objects;

/**
 * Sealed hierarchy representing the discrete lifecycle states of an A2A incident task.
 * <p>This hierarchy is immutable and unconditionally thread-safe.</p>
 */
public sealed interface TaskStatus permits
        TaskStatus.Submitted,
        TaskStatus.Working,
        TaskStatus.InputRequired,
        TaskStatus.Completed,
        TaskStatus.Rejected,
        TaskStatus.Failed {

    record Submitted() implements TaskStatus {}
    record Working() implements TaskStatus {}
    record InputRequired() implements TaskStatus {}
    record Completed() implements TaskStatus {}

    record Rejected(String reason) implements TaskStatus {
        public Rejected {
            Objects.requireNonNull(reason, "rejection reason must not be null");
        }
    }

    record Failed(String errorLog) implements TaskStatus {
        public Failed {
            Objects.requireNonNull(errorLog, "errorLog must not be null");
        }
    }

    /**
     * Returns the uppercase protocol name for the current status.
     *
     * @return uppercase protocol status string
     */
    default String name() {
        return switch (this) {
            case Submitted s -> "SUBMITTED";
            case Working w -> "WORKING";
            case InputRequired i -> "INPUT_REQUIRED";
            case Completed c -> "COMPLETED";
            case Rejected r -> "REJECTED";
            case Failed f -> "FAILED";
        };
    }

    /**
     * Indicates whether the status represents a terminal state.
     *
     * @return {@code true} if completed, rejected, or failed; {@code false} otherwise
     */
    default boolean isTerminal() {
        return this instanceof Completed || this instanceof Rejected || this instanceof Failed;
    }
}
