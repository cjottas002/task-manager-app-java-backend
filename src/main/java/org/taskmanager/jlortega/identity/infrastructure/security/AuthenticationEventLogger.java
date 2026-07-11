package org.taskmanager.jlortega.identity.infrastructure.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;

@Component
public class AuthenticationEventLogger {

	private static final Logger LOGGER = LoggerFactory.getLogger(AuthenticationEventLogger.class);
	private static final int MAXIMUM_USERNAME_LENGTH = 100;

	@EventListener
	public void onAuthenticationSuccess(AuthenticationSuccessEvent event) {
		if (event.getAuthentication() instanceof UsernamePasswordAuthenticationToken authentication) {
			LOGGER.info("Autenticación por contraseña correcta para usuario {}", safeUsername(authentication.getName()));
		}
	}

	@EventListener
	public void onAuthenticationFailure(AbstractAuthenticationFailureEvent event) {
		if (event.getAuthentication() instanceof UsernamePasswordAuthenticationToken authentication) {
			LOGGER.warn("Autenticación por contraseña fallida para usuario {}", safeUsername(authentication.getName()));
		}
	}

	private String safeUsername(String username) {
		if (username == null || username.isBlank()) {
			return "<desconocido>";
		}

		var sanitized = username.replaceAll("[\\p{Cntrl}]", "_");
		return sanitized.substring(0, Math.min(sanitized.length(), MAXIMUM_USERNAME_LENGTH));
	}
}
