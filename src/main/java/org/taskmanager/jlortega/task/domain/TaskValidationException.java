package org.taskmanager.jlortega.task.domain;

public class TaskValidationException extends IllegalArgumentException {

	public TaskValidationException(String message) {
		super(message);
	}
}
