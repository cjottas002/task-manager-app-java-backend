package org.taskmanager.jlortega.task.application;

public class InvalidTaskQueryException extends IllegalArgumentException {

	public InvalidTaskQueryException(String message) {
		super(message);
	}
}
