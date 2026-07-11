package org.taskmanager.jlortega.identity.infrastructure.security;

import org.taskmanager.jlortega.identity.application.AuthenticationTokenPolicy;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.security.autoconfigure.actuate.web.servlet.EndpointRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationEventPublisher;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.converter.RsaKeyConverters;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.savedrequest.NullRequestCache;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.Arrays;
import java.util.List;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(JwtProperties.class)
public class SecurityConfiguration {
	private static final String API_CONTENT_SECURITY_POLICY =
			"default-src 'none'; base-uri 'none'; frame-ancestors 'none'; form-action 'none'";
	private static final String WEB_CONTENT_SECURITY_POLICY =
			"default-src 'self'; base-uri 'self'; connect-src 'self'; font-src 'self'; "
					+ "form-action 'self'; frame-ancestors 'none'; img-src 'self' data:; "
					+ "object-src 'none'; script-src 'self'; style-src 'self'";
	private static final String PERMISSIONS_POLICY =
			"camera=(), geolocation=(), microphone=(), payment=(), usb=()";

	@Bean
	AuthenticationTokenPolicy authenticationTokenPolicy(JwtProperties properties) {
		return new AuthenticationTokenPolicy(properties.refreshTokenTtl());
	}

	@Bean
	PasswordEncoder passwordEncoder() {
		return PasswordEncoderFactories.createDelegatingPasswordEncoder();
	}

	@Bean
	DaoAuthenticationProvider daoAuthenticationProvider(
			DatabaseUserDetailsService userDetailsService,
			PasswordEncoder passwordEncoder) {
		var provider = new DaoAuthenticationProvider(userDetailsService);
		provider.setPasswordEncoder(passwordEncoder);
		return provider;
	}

	@Bean
	AuthenticationManager authenticationManager(
			DaoAuthenticationProvider provider,
			AuthenticationEventPublisher eventPublisher) {
		var manager = new ProviderManager(provider);
		manager.setAuthenticationEventPublisher(eventPublisher);
		return manager;
	}

	@Bean
	RsaKeyPair rsaKeyPair(JwtProperties properties, Environment environment) throws IOException, GeneralSecurityException {
		if (Arrays.asList(environment.getActiveProfiles()).contains("test")) {
			var generator = KeyPairGenerator.getInstance("RSA");
			generator.initialize(2048);
			var pair = generator.generateKeyPair();
			return new RsaKeyPair((RSAPublicKey) pair.getPublic(), (RSAPrivateKey) pair.getPrivate());
		}

		try (var publicKeyStream = properties.publicKey().getInputStream();
			 var privateKeyStream = properties.privateKey().getInputStream()) {
			var publicKey = (RSAPublicKey) RsaKeyConverters.x509().convert(publicKeyStream);
			var privateKey = (RSAPrivateKey) RsaKeyConverters.pkcs8().convert(privateKeyStream);
			return new RsaKeyPair(publicKey, privateKey);
		}
	}

	@Bean
	JwtEncoder jwtEncoder(RsaKeyPair keyPair) {
		return NimbusJwtEncoder.withKeyPair(keyPair.publicKey(), keyPair.privateKey())
				.algorithm(SignatureAlgorithm.RS256)
				.build();
	}

	@Bean
	JwtDecoder jwtDecoder(RsaKeyPair keyPair, JwtProperties properties) {
		var decoder = NimbusJwtDecoder.withPublicKey(keyPair.publicKey())
				.signatureAlgorithm(SignatureAlgorithm.RS256)
				.build();
		var issuerValidator = JwtValidators.createDefaultWithIssuer(properties.issuer());
		OAuth2TokenValidator<Jwt> audienceValidator = new JwtClaimValidator<List<String>>(
				JwtClaimNames.AUD,
				audiences -> audiences != null && audiences.contains(properties.audience()));
		OAuth2TokenValidator<Jwt> subjectValidator = new JwtClaimValidator<String>(
				JwtClaimNames.SUB,
				SecurityConfiguration::isUuid);
		decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
				issuerValidator,
				audienceValidator,
				subjectValidator));
		return decoder;
	}

	@Bean
	JwtAuthenticationConverter jwtAuthenticationConverter() {
		var authoritiesConverter = new JwtGrantedAuthoritiesConverter();
		authoritiesConverter.setAuthoritiesClaimName("roles");
		authoritiesConverter.setAuthorityPrefix("ROLE_");

		var authenticationConverter = new JwtAuthenticationConverter();
		authenticationConverter.setJwtGrantedAuthoritiesConverter(authoritiesConverter);
		return authenticationConverter;
	}

	@Bean
	@Order(Ordered.HIGHEST_PRECEDENCE)
	SecurityFilterChain apiSecurityFilterChain(
			HttpSecurity http,
			JwtAuthenticationConverter jwtAuthenticationConverter,
			RestAuthenticationEntryPoint authenticationEntryPoint,
			RestAccessDeniedHandler accessDeniedHandler) throws Exception {
		http
				.securityMatcher("/api/**")
				.csrf(AbstractHttpConfigurer::disable)
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.requestCache(cache -> cache.requestCache(new NullRequestCache()))
				.headers(headers -> headers
						.contentSecurityPolicy(csp -> csp.policyDirectives(API_CONTENT_SECURITY_POLICY))
						.referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.NO_REFERRER))
						.permissionsPolicyHeader(permissions -> permissions.policy(PERMISSIONS_POLICY)))
				.authorizeHttpRequests(authorize -> authorize
						.requestMatchers(
								HttpMethod.POST,
								"/api/v1/auth/login",
								"/api/v1/auth/refresh",
								"/api/v1/auth/logout")
						.permitAll()
						.anyRequest().authenticated())
				.exceptionHandling(exceptions -> exceptions
						.authenticationEntryPoint(authenticationEntryPoint)
						.accessDeniedHandler(accessDeniedHandler))
				.oauth2ResourceServer(resourceServer -> resourceServer
						.authenticationEntryPoint(authenticationEntryPoint)
						.accessDeniedHandler(accessDeniedHandler)
						.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)));
		return http.build();
	}

	@Bean
	SecurityFilterChain webSecurityFilterChain(
			HttpSecurity http,
			DaoAuthenticationProvider provider) throws Exception {
		http
				.authenticationProvider(provider)
				.headers(headers -> headers
						.contentSecurityPolicy(csp -> csp.policyDirectives(WEB_CONTENT_SECURITY_POLICY))
						.referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.NO_REFERRER))
						.permissionsPolicyHeader(permissions -> permissions.policy(PERMISSIONS_POLICY)))
				.authorizeHttpRequests(authorize -> authorize
						.requestMatchers(
								"/livez",
								"/readyz",
								"/login",
								"/error",
								"/css/**",
								"/images/**",
								"/favicon.ico",
								"/swagger-ui/**",
								"/v3/api-docs/**")
						.permitAll()
						.requestMatchers(EndpointRequest.toAnyEndpoint())
						.denyAll()
						.anyRequest().authenticated())
				.formLogin(form -> form
						.loginPage("/login")
						.loginProcessingUrl("/login")
						.defaultSuccessUrl("/tasks", false)
						.failureUrl("/login?error")
						.permitAll())
				.logout(logout -> logout
						.logoutUrl("/logout")
						.logoutSuccessUrl("/login?logout"))
				.httpBasic(AbstractHttpConfigurer::disable)
				.rememberMe(AbstractHttpConfigurer::disable);
		return http.build();
	}

	private static boolean isUuid(String subject) {
		if (subject == null) {
			return false;
		}
		try {
			java.util.UUID.fromString(subject);
			return true;
		} catch (IllegalArgumentException exception) {
			return false;
		}
	}
}
