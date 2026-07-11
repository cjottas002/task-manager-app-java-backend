package org.taskmanager.jlortega.identity.infrastructure.security;

import org.taskmanager.jlortega.identity.domain.UserAccount;
import org.taskmanager.jlortega.identity.domain.UserRole;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record UserPrincipal(
		UUID userId,
		String username,
		String password,
		UserRole role,
		boolean enabled) implements UserDetails {

	public UserPrincipal {
		Objects.requireNonNull(userId, "El identificador de usuario es obligatorio");
		Objects.requireNonNull(username, "El nombre de usuario es obligatorio");
		Objects.requireNonNull(password, "La contraseña es obligatoria");
		Objects.requireNonNull(role, "El rol es obligatorio");
	}

	public static UserPrincipal from(UserAccount account) {
		return new UserPrincipal(
				account.id(),
				account.username(),
				account.passwordHash(),
				account.role(),
				account.enabled());
	}

	@Override
	public Collection<? extends GrantedAuthority> getAuthorities() {
		return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
	}

	@Override
	public String getPassword() {
		return password;
	}

	@Override
	public String getUsername() {
		return username;
	}

	@Override
	public boolean isEnabled() {
		return enabled;
	}
}
