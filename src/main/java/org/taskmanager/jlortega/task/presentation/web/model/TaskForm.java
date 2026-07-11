package org.taskmanager.jlortega.task.presentation.web.model;

import org.taskmanager.jlortega.task.domain.Task;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public class TaskForm {

	@NotBlank(message = "Escribe un título para la tarea")
	@Size(max = Task.MAX_TITLE_LENGTH, message = "El título no puede superar los 150 caracteres")
	private String title = "";

	@Size(max = Task.MAX_DESCRIPTION_LENGTH, message = "La descripción no puede superar los 2.000 caracteres")
	private String description = "";

	@PositiveOrZero(message = "La versión de la tarea no es válida")
	private long version;

	public TaskForm() {
	}

	public TaskForm(Task task) {
		this.title = task.title();
		this.description = task.description();
		this.version = task.version();
	}

	public String getTitle() {
		return title;
	}

	public void setTitle(String title) {
		this.title = title;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public long getVersion() {
		return version;
	}

	public void setVersion(long version) {
		this.version = version;
	}
}
