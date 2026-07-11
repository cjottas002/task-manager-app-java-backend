package org.taskmanager.jlortega.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "task-manager.api.cors")
public record ApiCorsProperties(List<String> allowedOrigins) {

	public ApiCorsProperties {
		allowedOrigins = List.copyOf(allowedOrigins);
	}
}
