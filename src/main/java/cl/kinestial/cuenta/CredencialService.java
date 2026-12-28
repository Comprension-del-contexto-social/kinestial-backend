package cl.kinestial.cuenta;

import cl.kinestial.comun.Rechazo;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CredencialService {

	/** El texto solo existe en esta respuesta: no se puede volver a consultar. */
	public record CredencialEmitida(String credencial, Instant expiraEn) {
	}

	private static final Set<String> COMUNES = Set.of("12345678", "123456789", "1234567890", "87654321", "contraseña",
		"contrasena", "password", "qwerty", "qwertyuiop", "asdfghjkl", "kinestial", "paciente", "abcdefgh", "bienvenido");

	private final CredencialRepository credenciales;
	private final VinculoRepository vinculos;
	private final LimitadorIntentos limitador;
	private final PasswordEncoder codificador;
	private final Clock reloj;
	private final SecureRandom azar = new SecureRandom();

	CredencialService(CredencialRepository credenciales, VinculoRepository vinculos, LimitadorIntentos limitador,
			PasswordEncoder codificador, Clock reloj) {
		this.credenciales = credenciales;
		this.vinculos = vinculos;
		this.limitador = limitador;
		this.codificador = codificador;
		this.reloj = reloj;
	}

	/** Para la primera contraseña de una cuenta. */
	@Transactional
	public CredencialEmitida emitir(Cuenta cuenta, VinculoProfesional emisor) {
		if (cuenta.getEstado() != Cuenta.Estado.PENDIENTE) {
			throw Rechazo.conflicto("CUENTA_ACTIVA", "La cuenta ya está activa.");
		}
		return guardar(cuenta, emisor);
	}

	/** Para quien olvidó su contraseña. La anterior sirve hasta que se use la credencial: pedirla no deja a nadie fuera. */
	@Transactional
	public CredencialEmitida restablecer(Cuenta cuenta, VinculoProfesional emisor) {
		if (cuenta.getEstado() == Cuenta.Estado.PENDIENTE) {
			throw Rechazo.conflicto("CUENTA_PENDIENTE", "La cuenta todavía no se activa.");
		}
		// Con esa credencial se podría entrar como el especialista que esa persona también es.
		if (vinculos.existsByCuentaId(cuenta.getId())) {
			throw Rechazo.conflicto("NO_DISPONIBLE", "Esta cuenta no se puede restablecer desde la ficha.");
		}
		return guardar(cuenta, emisor);
	}

	private CredencialEmitida guardar(Cuenta cuenta, VinculoProfesional emisor) {
		byte[] bytes = new byte[32];
		azar.nextBytes(bytes);
		String valor = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
		credenciales.bloquear(cuenta.getId());
		credenciales.borrarSinUsar(cuenta.getId());
		var guardada = credenciales.save(new CredencialActivacion(cuenta, hash(valor), emisor, reloj.instant()));
		return new CredencialEmitida(valor, guardada.getExpiraEn());
	}

	/** El mismo error en todos los casos: no dice si falló el RUT, la credencial o el plazo. */
	@Transactional
	public void activar(String rut, String credencial, String contrasena) {
		// BCrypt solo considera los primeros 72 bytes: una contraseña más larga se rechaza en vez de cortarse.
		if (contrasena == null || contrasena.length() < 8 || contrasena.getBytes(StandardCharsets.UTF_8).length > 72) {
			throw Rechazo.invalido("La contraseña debe tener entre 8 y 72 caracteres.");
		}
		if (esObvia(contrasena, rut)) {
			throw Rechazo.invalido("Esa contraseña es fácil de adivinar. Elige otra.");
		}
		Instant ahora = reloj.instant();
		credenciales.porHash(hash(credencial == null ? "" : credencial))
			.filter(c -> c.sirve(rut, ahora))
			.orElseThrow(() -> new Rechazo(HttpStatus.BAD_REQUEST, "ACTIVACION_RECHAZADA", "No fue posible activar la cuenta."))
			.usar(codificador.encode(contrasena), ahora);
		limitador.liberar(rut);
	}

	/** Las primeras que se prueban contra una cuenta: el propio RUT, las más comunes y los caracteres repetidos. */
	private static boolean esObvia(String contrasena, String rut) {
		String limpia = contrasena.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
		String numero = rut == null ? "" : rut.split("-")[0];
		return limpia.chars().distinct().count() < 4
			|| numero.length() >= 7 && limpia.contains(numero)
			|| COMUNES.stream().anyMatch(comun -> limpia.replaceAll("\\d+$", "").equals(comun) || limpia.equals(comun));
	}

	/** Basta SHA-256 porque el valor es aleatorio y largo: no se puede adivinar probando. */
	private static String hash(String valor) {
		try {
			byte[] resumen = MessageDigest.getInstance("SHA-256").digest(valor.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(resumen);
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}
}
