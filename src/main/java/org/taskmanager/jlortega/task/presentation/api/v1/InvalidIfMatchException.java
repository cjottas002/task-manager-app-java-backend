package org.taskmanager.jlortega.task.presentation.api.v1;

public class InvalidIfMatchException extends RuntimeException {

	public InvalidIfMatchException() {
		super("La cabecera If-Match debe contener una versión ETag válida");
	}
}
