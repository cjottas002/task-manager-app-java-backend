package org.taskmanager.jlortega.identity.application;

import java.time.Instant;

public record AccessToken(String value, Instant expiresAt) {
}
