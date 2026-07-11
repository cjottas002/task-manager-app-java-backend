package org.taskmanager.jlortega.task.presentation.web.model;

import java.util.UUID;

public record TaskDeleteViewModel(UUID id, String title, long version) {
}
