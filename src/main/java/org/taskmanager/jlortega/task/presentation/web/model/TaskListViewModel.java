package org.taskmanager.jlortega.task.presentation.web.model;

import java.util.List;

public record TaskListViewModel(
		List<TaskListItemViewModel> tasks,
		long total,
		long pending,
		long completed,
		String activeFilter,
		long filteredTotal,
		int totalPages,
		int currentPage,
		int pageSize) {

	public TaskListViewModel {
		tasks = List.copyOf(tasks);
	}

	public boolean hasPrevious() {
		return currentPage > 0;
	}

	public boolean hasNext() {
		return currentPage + 1 < totalPages;
	}

	public int previousPage() {
		return Math.max(0, currentPage - 1);
	}

	public int nextPage() {
		return currentPage + 1;
	}

	public int pageNumber() {
		return currentPage + 1;
	}

	public long firstItem() {
		return filteredTotal == 0 ? 0 : (long) currentPage * pageSize + 1;
	}

	public long lastItem() {
		return Math.min(filteredTotal, (long) (currentPage + 1) * pageSize);
	}
}
