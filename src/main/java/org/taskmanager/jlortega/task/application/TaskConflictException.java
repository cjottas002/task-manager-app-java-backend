package org.taskmanager.jlortega.task.application;

import java.util.UUID;

public class TaskConflictException extends RuntimeException {

	private final UUID taskId;

	public TaskConflictException(UUID taskId) {
		super("La tarea ha cambiado desde que se abrió: " + taskId);
		this.taskId = taskId;
	}

	public UUID getTaskId() {
		return taskId;
	}
}
