package org.taskmanager.jlortega.task.application;

import java.util.UUID;

public class TaskNotFoundException extends RuntimeException {

	private final UUID taskId;

	public TaskNotFoundException(UUID taskId) {
		super("No existe la tarea " + taskId);
		this.taskId = taskId;
	}

	public UUID getTaskId() {
		return taskId;
	}
}
