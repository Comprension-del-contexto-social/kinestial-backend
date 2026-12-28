package cl.kinestial.config;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;

/** Errores que se responden antes de llegar a un controlador. Los textos son fijos, sin datos de la petición. */
final class JsonErrors {

	private JsonErrors() {
	}

	static void escribir(HttpServletResponse respuesta, HttpStatus estado, String codigo, String mensaje) throws IOException {
		respuesta.setStatus(estado.value());
		respuesta.setContentType("application/json;charset=UTF-8");
		respuesta.getWriter().write("{\"codigo\":\"%s\",\"mensaje\":\"%s\"}".formatted(codigo, mensaje));
	}
}
