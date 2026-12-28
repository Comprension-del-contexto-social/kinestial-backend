package cl.kinestial.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Cierra una sesión que lleva demasiado abierta, aunque se siga usando. Corre antes que Spring Security. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
class SessionLifetimeFilter extends OncePerRequestFilter {

	private final Clock reloj;
	private final Duration maxima;

	SessionLifetimeFilter(Clock reloj, @Value("${kinestial.sesion-maxima}") Duration maxima) {
		this.reloj = reloj;
		this.maxima = maxima;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest peticion, HttpServletResponse respuesta, FilterChain cadena)
			throws ServletException, IOException {
		HttpSession sesion = peticion.getSession(false);
		if (sesion != null && Instant.ofEpochMilli(sesion.getCreationTime()).plus(maxima).isBefore(reloj.instant())) {
			sesion.invalidate();
		}
		cadena.doFilter(peticion, respuesta);
	}
}
