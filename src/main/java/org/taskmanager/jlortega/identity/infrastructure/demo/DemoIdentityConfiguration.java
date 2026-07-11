package org.taskmanager.jlortega.identity.infrastructure.demo;

import org.jspecify.annotations.NonNull;
import org.taskmanager.jlortega.identity.application.port.UserAccountRepository;
import org.taskmanager.jlortega.identity.domain.UserAccount;
import org.taskmanager.jlortega.identity.domain.UserRole;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.Ordered;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.util.UUID;

@Profile("demo")
@Configuration(proxyBeanMethods = false)
public class DemoIdentityConfiguration {

	private static final UUID DEMO_USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
	private static final String DEMO_USERNAME = "demo";
	private static final String DEMO_PASSWORD_PROPERTY = "DEMO_PASSWORD";
	private static final String DEFAULT_DEMO_PASSWORD = "demo1234";

	@Bean
	ApplicationRunner enableDemoUser(
			UserAccountRepository userRepository,
			PasswordEncoder passwordEncoder,
			Clock clock,
			Environment environment) {
		return new DemoUserInitializer(userRepository, passwordEncoder, clock, environment);
	}

	private record DemoUserInitializer(
			UserAccountRepository userRepository,
			PasswordEncoder passwordEncoder,
			Clock clock,
			Environment environment) implements ApplicationRunner, Ordered {

		@Override
		public int getOrder() {
			return Ordered.HIGHEST_PRECEDENCE;
		}

		@Override
		public void run(@NonNull ApplicationArguments arguments) {
			var demoPassword = environment.getProperty(DEMO_PASSWORD_PROPERTY, DEFAULT_DEMO_PASSWORD);
			if (demoPassword.isBlank()) {
				throw new IllegalStateException("DEMO_PASSWORD no puede estar vacía");
			}

			var existingUser = userRepository.findById(DEMO_USER_ID)
					.orElseThrow(() -> new IllegalStateException(
							"No existe el usuario reservado para el perfil demo; comprueba la migración V4"));
			if (isAlreadyConfigured(existingUser, demoPassword, passwordEncoder)) {
				return;
			}
			var now = clock.instant();
			var enabledDemoUser = new UserAccount(
					DEMO_USER_ID,
					DEMO_USERNAME,
					passwordEncoder.encode(demoPassword),
					UserRole.USER,
					true,
					existingUser.createdAt(),
					now,
					existingUser.version());

			userRepository.save(enabledDemoUser);
		}

		private static boolean isAlreadyConfigured(
				UserAccount user,
				String rawPassword,
				PasswordEncoder passwordEncoder) {
			return user.enabled()
					&& user.username().equals(DEMO_USERNAME)
					&& user.role() == UserRole.USER
					&& user.passwordHash().startsWith("{")
					&& passwordEncoder.matches(rawPassword, user.passwordHash());
		}
	}
}
