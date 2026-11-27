package info.touret.observabilityagent.remediation.application.usecase;

import info.touret.observabilityagent.remediation.domain.model.IncidentTask;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@ApplicationScoped
public class TaskStore {

    private final Map<String, IncidentTask> tasks = new ConcurrentHashMap<>();

    public void put(IncidentTask task) {
        tasks.put(task.taskId().toString(), task);
    }

    public Optional<IncidentTask> get(String taskId) {
        return Optional.ofNullable(tasks.get(taskId));
    }

    public List<IncidentTask> all() {
        return Collections.unmodifiableList(new ArrayList<>(tasks.values()));
    }
}
