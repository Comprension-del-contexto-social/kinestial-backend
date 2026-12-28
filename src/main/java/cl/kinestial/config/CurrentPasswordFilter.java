package cl.kinestial.config;

import cl.kinestial.cuenta.CuentaAutenticada;
import cl.kinestial.cuenta.CuentaRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/** Cierra las sesiones que se abrieron con una contraseña anterior. */
class CurrentPasswordFilter extends OncePerRequestFilter {

	private final CuentaRepository cuentas;

	CurrentPasswordFilter(CuentaRepository cuentas) {
		this.cuentas = cuentas;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest peticion, HttpServletResponse respuesta, FilterChain cadena)
			throws ServletException, IOException {
		Authentication quien = SecurityContextHolder.getContext().getAuthentication();
		if (quien != null && quien.getPrincipal() instanceof CuentaAutenticada(var id, var version)
				&& !cuentas.accesoVigente(id, version)) {
			SecurityContextHolder.clearContext();
			HttpSession sesion = peticion.getSession(false);
			if (sesion != null) {
				sesion.invalidate();
			}
		}
		cadena.doFilter(peticion, respuesta);
	}
}
