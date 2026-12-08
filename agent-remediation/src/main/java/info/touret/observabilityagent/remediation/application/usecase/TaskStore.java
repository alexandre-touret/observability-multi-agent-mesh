package info.touret.observabilityagent.remediation.application.usecase;

import info.touret.observabilityagent.remediation.domain.model.IncidentTask;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe in-memory registry for remediation incident tasks.
 */
@ApplicationScoped
public final class TaskStore {

    private final Map<String, IncidentTask> tasks = new ConcurrentHashMap<>();

    public void put(IncidentTask task) {
        save(task);
    }

    public void save(IncidentTask task) {
        if (task != null && task.taskId() != null) {
            tasks.put(task.taskId().toString(), task);
        }
    }

    public Optional<IncidentTask> get(String taskId) {
        if (taskId == null) return Optional.empty();
        return Optional.ofNullable(tasks.get(taskId));
    }

    public List<IncidentTask> all() {
        return List.copyOf(tasks.values());
    }

    public void clear() {
        tasks.clear();
    }
}
