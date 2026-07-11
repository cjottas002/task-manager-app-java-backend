package org.taskmanager.jlortega.task.presentation.web;

import org.taskmanager.jlortega.identity.application.CurrentUserProvider;
import org.taskmanager.jlortega.task.application.TaskNotFoundException;
import org.taskmanager.jlortega.task.application.TaskPage;
import org.taskmanager.jlortega.task.application.TaskService;
import org.taskmanager.jlortega.task.domain.Task;
import org.taskmanager.jlortega.task.domain.TaskStatus;
import org.taskmanager.jlortega.task.presentation.web.mapper.TaskViewModelMapper;
import org.taskmanager.jlortega.task.presentation.web.model.TaskForm;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Controller
public class TaskController {
	private static final String DEFAULT_PAGE_SIZE = "20";
	private static final int MAX_PAGE_SIZE = 50;

	private final TaskService taskService;
	private final TaskViewModelMapper mapper;
	private final CurrentUserProvider currentUserProvider;

	public TaskController(
			TaskService taskService,
			TaskViewModelMapper mapper,
			CurrentUserProvider currentUserProvider) {
		this.taskService = taskService;
		this.mapper = mapper;
		this.currentUserProvider = currentUserProvider;
	}

	@GetMapping("/")
	public String home() {
		return "redirect:/tasks";
	}

	@GetMapping("/tasks")
	public String list(
			@RequestParam(name = "status", defaultValue = "all") String status,
			@RequestParam(name = "page", defaultValue = "0") int page,
			@RequestParam(name = "size", defaultValue = DEFAULT_PAGE_SIZE) int size,
			Model model) {
		var ownerId = currentUserProvider.requireUserId();
		var activeStatus = normalizeStatus(status);
		var activeFilter = toFilterValue(activeStatus);
		var normalizedPage = Math.max(0, page);
		var normalizedSize = Math.min(MAX_PAGE_SIZE, Math.max(1, size));
		var taskPage = taskService.findPage(ownerId, activeStatus, normalizedPage, normalizedSize);

		if (normalizedPage > 0
				&& (taskPage.totalPages() == 0 || normalizedPage >= taskPage.totalPages())) {
			var lastPage = Math.max(0, taskPage.totalPages() - 1);
			return "redirect:/tasks?status=" + activeFilter
					+ "&page=" + lastPage
					+ "&size=" + normalizedSize;
		}

		var total = countTasks(ownerId, Optional.empty(), activeStatus, taskPage);
		var pending = countTasks(ownerId, Optional.of(TaskStatus.PENDING), activeStatus, taskPage);
		var completed = Math.max(0, total - pending);
		var viewModel = mapper.toListViewModel(taskPage, total, pending, completed, activeFilter);
		model.addAttribute("page", viewModel);
		return "tasks/list";
	}

	@GetMapping("/tasks/new")
	public String showCreateForm(Model model) {
		model.addAttribute("taskForm", new TaskForm());
		configureForm(model, "Nueva tarea", "/tasks", "Crear tarea");
		return "tasks/form";
	}

	@PostMapping("/tasks")
	public String create(
			@Valid @ModelAttribute("taskForm") TaskForm form,
			BindingResult bindingResult,
			Model model,
			RedirectAttributes redirectAttributes) {
		if (bindingResult.hasErrors()) {
			configureForm(model, "Nueva tarea", "/tasks", "Crear tarea");
			return "tasks/form";
		}

		var ownerId = currentUserProvider.requireUserId();
		taskService.create(ownerId, form.getTitle(), form.getDescription());
		redirectAttributes.addFlashAttribute("successMessage", "Tarea creada correctamente");
		return "redirect:/tasks";
	}

	@GetMapping("/tasks/{id}/edit")
	public String showEditForm(@PathVariable UUID id, Model model) {
		var ownerId = currentUserProvider.requireUserId();
		var task = findRequired(ownerId, id);
		model.addAttribute("taskForm", new TaskForm(task));
		configureForm(model, "Editar tarea", "/tasks/" + id, "Guardar cambios");
		return "tasks/form";
	}

	@PostMapping("/tasks/{id}")
	public String update(
			@PathVariable UUID id,
			@Valid @ModelAttribute("taskForm") TaskForm form,
			BindingResult bindingResult,
			Model model,
			RedirectAttributes redirectAttributes) {
		var ownerId = currentUserProvider.requireUserId();
		if (bindingResult.hasErrors()) {
			configureForm(model, "Editar tarea", "/tasks/" + id, "Guardar cambios");
			return "tasks/form";
		}

		taskService.update(ownerId, id, form.getVersion(), form.getTitle(), form.getDescription());
		redirectAttributes.addFlashAttribute("successMessage", "Cambios guardados");
		return "redirect:/tasks";
	}

	@PostMapping("/tasks/{id}/status")
	public String setStatus(
			@PathVariable UUID id,
			@RequestParam long version,
			@RequestParam TaskStatus status,
			RedirectAttributes redirectAttributes) {
		var ownerId = currentUserProvider.requireUserId();
		var task = taskService.setStatus(ownerId, id, version, status);
		var message = task.status() == TaskStatus.COMPLETED
				? "Tarea completada"
				: "Tarea reabierta";
		redirectAttributes.addFlashAttribute("successMessage", message);
		return "redirect:/tasks";
	}

	@GetMapping("/tasks/{id}/delete")
	public String showDeleteConfirmation(@PathVariable UUID id, Model model) {
		var ownerId = currentUserProvider.requireUserId();
		model.addAttribute("task", mapper.toDeleteViewModel(findRequired(ownerId, id)));
		return "tasks/delete";
	}

	@PostMapping("/tasks/{id}/delete")
	public String delete(
			@PathVariable UUID id,
			@RequestParam long version,
			RedirectAttributes redirectAttributes) {
		var ownerId = currentUserProvider.requireUserId();
		taskService.delete(ownerId, id, version);
		redirectAttributes.addFlashAttribute("successMessage", "Tarea eliminada");
		return "redirect:/tasks";
	}

	private Task findRequired(UUID ownerId, UUID id) {
		return taskService.findById(ownerId, id)
				.orElseThrow(() -> new TaskNotFoundException(id));
	}

	private long countTasks(
			UUID ownerId,
			Optional<TaskStatus> requestedStatus,
			Optional<TaskStatus> activeStatus,
			TaskPage activePage) {
		if (requestedStatus.equals(activeStatus)) {
			return activePage.totalElements();
		}
		return taskService.findPage(ownerId, requestedStatus, 0, 1).totalElements();
	}

	private Optional<TaskStatus> normalizeStatus(String status) {
		return switch (status == null ? "" : status.toLowerCase(Locale.ROOT)) {
			case "pending" -> Optional.of(TaskStatus.PENDING);
			case "completed" -> Optional.of(TaskStatus.COMPLETED);
			default -> Optional.empty();
		};
	}

	private String toFilterValue(Optional<TaskStatus> status) {
		return status
				.map(value -> value.name().toLowerCase(Locale.ROOT))
				.orElse("all");
	}

	private void configureForm(Model model, String title, String action, String submitLabel) {
		model.addAttribute("pageTitle", title);
		model.addAttribute("formAction", action);
		model.addAttribute("submitLabel", submitLabel);
	}
}
