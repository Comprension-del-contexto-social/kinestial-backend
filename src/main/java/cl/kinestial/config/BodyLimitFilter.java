package cl.kinestial.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Tamaño máximo del cuerpo. Solo una sesión de medición lleva series largas. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class BodyLimitFilter extends OncePerRequestFilter {

	/** Unos 15 minutos a 30 fotogramas por segundo. */
	static final long SESION = 20L * 1024 * 1024;
	static final long NORMAL = 64L * 1024;

	@Override
	protected void doFilterInternal(HttpServletRequest peticion, HttpServletResponse respuesta, FilterChain cadena)
			throws ServletException, IOException {
		boolean esSesion = peticion.getMethod().equals("PUT") && peticion.getRequestURI().contains("/sesiones/");
		if (peticion.getContentLengthLong() > (esSesion ? SESION : NORMAL)) {
			JsonErrors.escribir(respuesta, HttpStatus.CONTENT_TOO_LARGE, "CUERPO_MUY_GRANDE", "Los datos superan el tamaño admitido.");
		} else if (peticion.getHeader("Transfer-Encoding") != null) {
			// Sin el largo declarado no se puede aplicar el límite.
			JsonErrors.escribir(respuesta, HttpStatus.LENGTH_REQUIRED, "PETICION_NO_ADMITIDA", "No fue posible completar la acción.");
		} else {
			cadena.doFilter(peticion, respuesta);
		}
	}
}
