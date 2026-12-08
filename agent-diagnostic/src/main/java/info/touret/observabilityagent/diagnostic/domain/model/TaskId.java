package info.touret.observabilityagent.diagnostic.domain.model;

import java.util.Objects;
import java.util.UUID;

/**
 * Strongly-typed immutable Value Object representing a unique task identifier in the A2A protocol.
 * <p>This object is immutable and unconditionally thread-safe.</p>
 *
 * @param value the underlying non-null UUID value
 */
public record TaskId(UUID value) {

    public TaskId {
        Objects.requireNonNull(value, "TaskId value must not be null");
    }

    /**
     * Creates a new TaskId from an existing UUID.
     *
     * @param value the UUID to encapsulate
     * @return a new TaskId instance
     * @throws NullPointerException if {@code value} is {@code null}
     */
    public static TaskId from(UUID value) {
        return new TaskId(value);
    }

    /**
     * Generates a new random TaskId.
     *
     * @return a newly generated TaskId instance
     */
    public static TaskId generate() {
        return new TaskId(UUID.randomUUID());
    }

    /**
     * Parses a TaskId from its string representation.
     *
     * @param id the UUID string representation
     * @return a new TaskId instance
     * @throws NullPointerException if {@code id} is {@code null}
     * @throws IllegalArgumentException if {@code id} does not conform to UUID string format
     */
    public static TaskId fromString(String id) {
        Objects.requireNonNull(id, "TaskId string must not be null");
        return new TaskId(UUID.fromString(id));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
