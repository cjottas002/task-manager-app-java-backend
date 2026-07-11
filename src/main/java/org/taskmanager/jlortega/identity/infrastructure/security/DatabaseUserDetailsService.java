package org.taskmanager.jlortega.identity.infrastructure.security;

import org.taskmanager.jlortega.identity.application.port.UserAccountRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public final class DatabaseUserDetailsService implements UserDetailsService {

	private final UserAccountRepository userRepository;

	public DatabaseUserDetailsService(UserAccountRepository userRepository) {
		this.userRepository = userRepository;
	}

	@Override
	public UserDetails loadUserByUsername(String username) {
		return userRepository.findByUsername(username)
				.map(UserPrincipal::from)
				.orElseThrow(() -> new UsernameNotFoundException("Credenciales no válidas"));
	}
}
