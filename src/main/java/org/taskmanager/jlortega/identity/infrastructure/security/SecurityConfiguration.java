package org.taskmanager.jlortega.identity.infrastructure.security;

import org.taskmanager.jlortega.config.ApiCorsProperties;
import org.taskmanager.jlortega.identity.application.AuthenticationTokenPolicy;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.security.autoconfigure.actuate.web.servlet.EndpointRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationEventPublisher;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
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
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.Arrays;
import java.util.List;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({JwtProperties.class, ApiCorsProperties.class})
public class SecurityConfiguration {
	private static final String CONTENT_SECURITY_POLICY =
			"default-src 'self'; base-uri 'none'; connect-src 'self'; font-src 'self'; "
					+ "form-action 'none'; frame-ancestors 'none'; img-src 'self' data:; "
					+ "object-src 'none'; script-src 'self'; style-src 'self' 'unsafe-inline'";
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
	CorsConfigurationSource corsConfigurationSource(ApiCorsProperties properties) {
		var configuration = new CorsConfiguration();
		configuration.setAllowedOrigins(properties.allowedOrigins());
		configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
		configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "If-Match"));
		configuration.setExposedHeaders(List.of("ETag", "Location"));
		configuration.setAllowCredentials(false);
		configuration.setMaxAge(3600L);

		var source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/api/**", configuration);
		return source;
	}

	@Bean
	SecurityFilterChain securityFilterChain(
			HttpSecurity http,
			JwtAuthenticationConverter jwtAuthenticationConverter,
			RestAuthenticationEntryPoint authenticationEntryPoint,
			RestAccessDeniedHandler accessDeniedHandler) throws Exception {
		http
				.csrf(AbstractHttpConfigurer::disable)
				.cors(Customizer.withDefaults())
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.requestCache(cache -> cache.requestCache(new NullRequestCache()))
				.headers(headers -> headers
						.contentSecurityPolicy(csp -> csp.policyDirectives(CONTENT_SECURITY_POLICY))
						.referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.NO_REFERRER))
						.permissionsPolicyHeader(permissions -> permissions.policy(PERMISSIONS_POLICY)))
				.authorizeHttpRequests(authorize -> authorize
						.requestMatchers(
								HttpMethod.POST,
								"/api/v1/auth/login",
								"/api/v1/auth/refresh",
								"/api/v1/auth/logout")
						.permitAll()
						.requestMatchers(
								"/livez",
								"/readyz",
								"/error",
								"/swagger-ui.html",
								"/swagger-ui/**",
								"/v3/api-docs/**")
						.permitAll()
						.requestMatchers(EndpointRequest.toAnyEndpoint())
						.denyAll()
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
