package cl.kinestial.cuenta;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Frena la prueba de contraseñas: cinco fallos seguidos con un RUT desde el mismo equipo lo detienen
 * por cinco minutos. No reemplaza al bloqueo de la cuenta, que es de prioridad 2.
 */
@Component
class LimitadorIntentos {

	static final int MAXIMO = 5;
	static final Duration ESPERA = Duration.ofMinutes(5);

	private record Fallos(int cantidad, Instant ultimo) {
	}

	private final Map<String, Fallos> porClave = new ConcurrentHashMap<>();
	private final Clock reloj;

	LimitadorIntentos(Clock reloj) {
		this.reloj = reloj;
	}

	boolean detenido(String clave) {
		Fallos fallos = porClave.get(clave);
		return fallos != null && fallos.cantidad >= MAXIMO && !vencido(fallos);
	}

	void fallo(String clave) {
		porClave.values().removeIf(this::vencido);
		porClave.merge(clave, new Fallos(1, reloj.instant()), (antes, uno) -> new Fallos(antes.cantidad + 1, uno.ultimo));
	}

	void acierto(String clave) {
		porClave.remove(clave);
	}

	/** Con una contraseña nueva, los fallos con la anterior ya no cuentan. */
	void liberar(String rut) {
		porClave.keySet().removeIf(clave -> clave.endsWith("|" + rut));
	}

	private boolean vencido(Fallos fallos) {
		return fallos.ultimo.plus(ESPERA).isBefore(reloj.instant());
	}
}
