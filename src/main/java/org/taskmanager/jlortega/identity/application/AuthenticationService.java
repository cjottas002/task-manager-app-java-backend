package org.taskmanager.jlortega.identity.application;

import org.taskmanager.jlortega.identity.application.port.AccessTokenIssuer;
import org.taskmanager.jlortega.identity.application.port.RefreshTokenGenerator;
import org.taskmanager.jlortega.identity.application.port.RefreshTokenRepository;
import org.taskmanager.jlortega.identity.application.port.UserAccountRepository;
import org.taskmanager.jlortega.identity.domain.RefreshToken;
import org.taskmanager.jlortega.identity.domain.UserAccount;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Service
public class AuthenticationService {

	private final UserAccountRepository userRepository;
	private final RefreshTokenRepository refreshTokenRepository;
	private final AccessTokenIssuer accessTokenIssuer;
	private final RefreshTokenGenerator refreshTokenGenerator;
	private final Clock clock;
	private final Duration refreshTokenTtl;

	public AuthenticationService(
			UserAccountRepository userRepository,
			RefreshTokenRepository refreshTokenRepository,
			AccessTokenIssuer accessTokenIssuer,
			RefreshTokenGenerator refreshTokenGenerator,
			Clock clock,
			AuthenticationTokenPolicy tokenPolicy) {
		this.userRepository = userRepository;
		this.refreshTokenRepository = refreshTokenRepository;
		this.accessTokenIssuer = accessTokenIssuer;
		this.refreshTokenGenerator = refreshTokenGenerator;
		this.clock = clock;
		this.refreshTokenTtl = tokenPolicy.refreshTokenTtl();
	}

	@Transactional
	public IssuedTokenPair issueForUser(UUID userId) {
		var user = findEnabledUser(userId);
		return issuePair(user, Instant.now(clock));
	}

	@Transactional(readOnly = true)
	public UserAccount currentUser(UUID userId) {
		return findEnabledUser(userId);
	}

	@Transactional(noRollbackFor = InvalidAuthenticationException.class)
	public IssuedTokenPair refresh(String rawRefreshToken) {
		var now = Instant.now(clock);
		var hash = refreshTokenGenerator.hash(rawRefreshToken);
		var currentToken = refreshTokenRepository.findByTokenHashForUpdate(hash)
				.orElseThrow(InvalidAuthenticationException::new);

		if (currentToken.isExpired(now)) {
			refreshTokenRepository.save(currentToken.revoke(now));
			throw new InvalidAuthenticationException();
		}
		if (currentToken.isRevoked()) {
			refreshTokenRepository.revokeAllActiveByUserId(currentToken.userId(), now);
			throw new InvalidAuthenticationException();
		}

		var user = findEnabledUser(currentToken.userId());
		refreshTokenRepository.save(currentToken.revoke(now));
		return issuePair(user, now);
	}

	@Transactional
	public void logout(String rawRefreshToken) {
		var now = Instant.now(clock);
		var hash = refreshTokenGenerator.hash(rawRefreshToken);
		refreshTokenRepository.findByTokenHashForUpdate(hash)
				.filter(token -> token.isActive(now))
				.ifPresent(token -> refreshTokenRepository.save(token.revoke(now)));
	}

	private IssuedTokenPair issuePair(UserAccount user, Instant now) {
		var accessToken = accessTokenIssuer.issue(user);
		var generatedRefresh = refreshTokenGenerator.generate();
		var refreshExpiresAt = now.plus(refreshTokenTtl);
		var refreshToken = RefreshToken.issue(user.id(), generatedRefresh.hash(), refreshExpiresAt, now);
		refreshTokenRepository.save(refreshToken);
		return new IssuedTokenPair(
				accessToken.value(),
				accessToken.expiresAt(),
				generatedRefresh.value(),
				refreshExpiresAt);
	}

	private UserAccount findEnabledUser(UUID userId) {
		var user = userRepository.findById(userId).orElseThrow(InvalidAuthenticationException::new);
		if (!user.enabled()) {
			throw new InvalidAuthenticationException();
		}
		return user;
	}
}
