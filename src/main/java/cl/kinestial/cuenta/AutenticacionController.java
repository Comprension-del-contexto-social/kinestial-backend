package cl.kinestial.cuenta;

import cl.kinestial.cuenta.AutenticacionService.Ingreso;
import cl.kinestial.cuenta.AutenticacionService.Usuario;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/autenticacion")
class AutenticacionController {

	record DatosIngreso(String rut, String contrasena) {
	}

	record DatosActivacion(String rut, String credencial, String contrasena) {
	}

	private final AutenticacionService autenticacion;
	private final CredencialService credenciales;
	private final SecurityContextRepository contextos;
	private final CsrfTokenRepository csrf;

	AutenticacionController(AutenticacionService autenticacion, CredencialService credenciales,
			SecurityContextRepository contextos, CsrfTokenRepository csrf) {
		this.autenticacion = autenticacion;
		this.credenciales = credenciales;
		this.contextos = contextos;
		this.csrf = csrf;
	}

	@PostMapping("/ingresar")
	Usuario ingresar(@RequestBody DatosIngreso datos, HttpServletRequest peticion, HttpServletResponse respuesta) {
		Ingreso ingreso = autenticacion.ingresar(datos.rut(), datos.contrasena(), peticion.getRemoteAddr());
		// Una sesión nueva, no la que hubiera: nadie puede dejar preparada una antes del ingreso.
		cerrarSesion(peticion);
		SecurityContext contexto = SecurityContextHolder.createEmptyContext();
		contexto.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
			ingreso.cuenta(), null, List.of(new SimpleGrantedAuthority("ROLE_" + ingreso.usuario().rol()))));
		SecurityContextHolder.setContext(contexto);
		contextos.saveContext(contexto, peticion, respuesta);
		csrf.saveToken(csrf.generateToken(peticion), peticion, respuesta);
		return ingreso.usuario();
	}

	@PostMapping("/activar")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void activar(@RequestBody DatosActivacion datos) {
		credenciales.activar(datos.rut(), datos.credencial(), datos.contrasena());
	}

	@PostMapping("/salir")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void salir(HttpServletRequest peticion) {
		cerrarSesion(peticion);
		SecurityContextHolder.clearContext();
	}

	@GetMapping("/yo")
	Usuario yo(@AuthenticationPrincipal CuentaAutenticada cuenta) {
		return autenticacion.yo(cuenta);
	}

	private static void cerrarSesion(HttpServletRequest peticion) {
		HttpSession sesion = peticion.getSession(false);
		if (sesion != null) {
			sesion.invalidate();
		}
	}
}
