package org.taskmanager.jlortega.task.presentation.web;

import org.taskmanager.jlortega.task.application.TaskConflictException;
import org.taskmanager.jlortega.task.application.TaskNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@ControllerAdvice(assignableTypes = TaskController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TaskWebExceptionHandler {

	@ExceptionHandler(TaskNotFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	public String handleTaskNotFound(TaskNotFoundException exception, Model model) {
		model.addAttribute("taskId", exception.getTaskId());
		return "errors/not-found";
	}

	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	public String handleInvalidIdentifier() {
		return "errors/bad-request";
	}

	@ExceptionHandler({TaskConflictException.class, ObjectOptimisticLockingFailureException.class})
	@ResponseStatus(HttpStatus.CONFLICT)
	public String handleTaskConflict() {
		return "errors/conflict";
	}
}
