package info.touret.observabilityagent.remediation.domain.model;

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
    record Rejected(String reason) implements TaskStatus {}
    record Failed(String errorLog) implements TaskStatus {}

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
}
