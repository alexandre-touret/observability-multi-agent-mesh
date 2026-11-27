package info.touret.observabilityagent.sentinel.domain.model;

import java.util.Objects;
import java.util.UUID;

public record TaskId(UUID value) {

    public TaskId {
        Objects.requireNonNull(value, "TaskId value must not be null");
    }

    public static TaskId generate() {
        return new TaskId(UUID.randomUUID());
    }

    public static TaskId fromString(String id) {
        Objects.requireNonNull(id, "TaskId string must not be null");
        return new TaskId(UUID.fromString(id));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
