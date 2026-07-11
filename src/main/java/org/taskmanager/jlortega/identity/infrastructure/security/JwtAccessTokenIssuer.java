package org.taskmanager.jlortega.identity.infrastructure.security;

import org.taskmanager.jlortega.identity.application.AccessToken;
import org.taskmanager.jlortega.identity.application.port.AccessTokenIssuer;
import org.taskmanager.jlortega.identity.domain.UserAccount;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Component
public final class JwtAccessTokenIssuer implements AccessTokenIssuer {

	private final JwtEncoder jwtEncoder;
	private final JwtProperties properties;
	private final Clock clock;

	public JwtAccessTokenIssuer(JwtEncoder jwtEncoder, JwtProperties properties, Clock clock) {
		this.jwtEncoder = jwtEncoder;
		this.properties = properties;
		this.clock = clock;
	}

	@Override
	public AccessToken issue(UserAccount user) {
		var now = Instant.now(clock);
		var expiresAt = now.plus(properties.accessTokenTtl());
		var claims = JwtClaimsSet.builder()
				.issuer(properties.issuer())
				.subject(user.id().toString())
				.audience(List.of(properties.audience()))
				.issuedAt(now)
				.notBefore(now)
				.expiresAt(expiresAt)
				.id(UUID.randomUUID().toString())
				.claim("roles", List.of(user.role().name()))
				.build();
		var value = jwtEncoder.encode(JwtEncoderParameters.from(claims)).getTokenValue();
		return new AccessToken(value, expiresAt);
	}
}
