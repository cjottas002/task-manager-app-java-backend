package org.taskmanager.jlortega.identity.application.port;

import org.taskmanager.jlortega.identity.application.GeneratedRefreshToken;

public interface RefreshTokenGenerator {

	GeneratedRefreshToken generate();

	String hash(String token);
}
