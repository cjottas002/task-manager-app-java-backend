package org.taskmanager.jlortega.identity.application;

import org.springframework.security.core.Authentication;

import java.util.UUID;

public interface CurrentUserProvider {

	UUID requireUserId();

	UUID requireUserId(Authentication authentication);
}
