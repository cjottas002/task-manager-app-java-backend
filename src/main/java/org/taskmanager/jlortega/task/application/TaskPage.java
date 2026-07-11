package org.taskmanager.jlortega.task.application;

import org.taskmanager.jlortega.task.domain.Task;

import java.util.List;

public record TaskPage(
		List<Task> items,
		long totalElements,
		int totalPages,
		int page,
		int size) {

	public TaskPage {
		items = List.copyOf(items);
	}
}
