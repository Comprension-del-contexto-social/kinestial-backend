package cl.kinestial.comun;

import org.springframework.http.HttpStatus;

/** Respuesta de error del contrato: un código estable y un mensaje neutro que la web muestra tal cual. */
public class Rechazo extends RuntimeException {

	private final HttpStatus estado;
	private final String codigo;

	public Rechazo(HttpStatus estado, String codigo, String mensaje) {
		super(mensaje);
		this.estado = estado;
		this.codigo = codigo;
	}

	/** También para lo que existe pero es ajeno: así no se revela que existe. */
	public static Rechazo noExiste() {
		return new Rechazo(HttpStatus.NOT_FOUND, "NO_ENCONTRADO", "No se encontró lo que buscas.");
	}

	public static Rechazo invalido(String mensaje) {
		return new Rechazo(HttpStatus.BAD_REQUEST, "DATOS_INVALIDOS", mensaje);
	}

	public static Rechazo conflicto(String codigo, String mensaje) {
		return new Rechazo(HttpStatus.CONFLICT, codigo, mensaje);
	}

	public static Rechazo sinPermiso() {
		return new Rechazo(HttpStatus.FORBIDDEN, "SIN_PERMISO", "No tienes permiso para esta acción.");
	}

	public HttpStatus estado() {
		return estado;
	}

	public CuerpoError cuerpo() {
		return new CuerpoError(codigo, getMessage());
	}

	public record CuerpoError(String codigo, String mensaje) {
	}
}
