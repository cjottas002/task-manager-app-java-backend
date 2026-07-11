package org.taskmanager.jlortega.identity.application;

public class InvalidAuthenticationException extends RuntimeException {

	public InvalidAuthenticationException() {
		super("Las credenciales o el refresh token no son válidos");
	}
}
