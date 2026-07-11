package org.taskmanager.jlortega.task.presentation.web.mapper;

import org.taskmanager.jlortega.task.application.TaskPage;
import org.taskmanager.jlortega.task.domain.Task;
import org.taskmanager.jlortega.task.domain.TaskStatus;
import org.taskmanager.jlortega.task.presentation.web.model.TaskDeleteViewModel;
import org.taskmanager.jlortega.task.presentation.web.model.TaskListItemViewModel;
import org.taskmanager.jlortega.task.presentation.web.model.TaskListViewModel;
import org.springframework.stereotype.Component;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

@Component
public final class TaskViewModelMapper {

	private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter
			.ofPattern("dd MMM · HH:mm", Locale.forLanguageTag("es-ES"))
			.withZone(ZoneId.of("Europe/Madrid"));

	public TaskListViewModel toListViewModel(
			TaskPage page,
			long total,
			long pending,
			long completed,
			String activeFilter) {
		var items = page.items().stream().map(this::toListItem).toList();
		return new TaskListViewModel(
				items,
				total,
				pending,
				completed,
				activeFilter,
				page.totalElements(),
				page.totalPages(),
				page.page(),
				page.size());
	}

	public TaskDeleteViewModel toDeleteViewModel(Task task) {
		return new TaskDeleteViewModel(task.id(), task.title(), task.version());
	}

	private TaskListItemViewModel toListItem(Task task) {
		var completed = task.status() == TaskStatus.COMPLETED;
		return new TaskListItemViewModel(
				task.id(),
				task.id().toString().substring(0, 8).toUpperCase(Locale.ROOT),
				task.title(),
				task.description(),
				completed ? "Completada" : "Pendiente",
				completed,
				task.version(),
				DATE_FORMATTER.format(task.createdAt()),
				task.createdAt().toString());
	}

}
