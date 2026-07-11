package org.taskmanager.jlortega.identity.infrastructure.security;

import org.taskmanager.jlortega.identity.application.GeneratedRefreshToken;
import org.taskmanager.jlortega.identity.application.port.RefreshTokenGenerator;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

@Component
public final class SecureRefreshTokenGenerator implements RefreshTokenGenerator {

	private static final int TOKEN_BYTES = 32;
	private final SecureRandom secureRandom = new SecureRandom();

	@Override
	public GeneratedRefreshToken generate() {
		var bytes = new byte[TOKEN_BYTES];
		secureRandom.nextBytes(bytes);
		var value = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
		return new GeneratedRefreshToken(value, hash(value));
	}

	@Override
	public String hash(String token) {
		if (token == null || token.isBlank()) {
			return "";
		}
		try {
			var digest = MessageDigest.getInstance("SHA-256");
			return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
		} catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("SHA-256 no está disponible", exception);
		}
	}
}
