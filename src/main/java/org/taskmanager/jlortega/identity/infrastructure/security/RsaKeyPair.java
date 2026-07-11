package org.taskmanager.jlortega.identity.infrastructure.security;

import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.Objects;

public record RsaKeyPair(RSAPublicKey publicKey, RSAPrivateKey privateKey) {

	public RsaKeyPair {
		Objects.requireNonNull(publicKey, "La clave pública es obligatoria");
		Objects.requireNonNull(privateKey, "La clave privada es obligatoria");
	}
}
