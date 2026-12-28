package cl.kinestial.config;

import cl.kinestial.cuenta.CuentaRepository;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfException;

@Configuration
class SecurityConfig {

	@Bean
	SecurityFilterChain filtros(HttpSecurity http, CookieCsrfTokenRepository csrf, SecurityContextRepository contextos,
			CuentaRepository cuentas) {
		return http
			.addFilterBefore(new CurrentPasswordFilter(cuentas), AuthorizationFilter.class)
			.authorizeHttpRequests(rutas -> rutas
				.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
				.requestMatchers("/error").denyAll()
				.requestMatchers("/api/autenticacion/ingresar", "/api/autenticacion/activar", "/api/autenticacion/salir").permitAll()
				.requestMatchers("/api/pacientes/**").hasRole("ESPECIALISTA")
				.requestMatchers("/api/mi-panel/**").hasRole("PACIENTE")
				.anyRequest().authenticated())
			// El token viaja en una cookie legible y la web lo devuelve en X-XSRF-TOKEN.
			.csrf(c -> c.spa().csrfTokenRepository(csrf))
			.securityContext(c -> c.securityContextRepository(contextos))
			.requestCache(c -> c.disable())
			.formLogin(c -> c.disable())
			.httpBasic(c -> c.disable())
			.logout(c -> c.disable())
			.exceptionHandling(e -> e
				.authenticationEntryPoint((peticion, respuesta, error) ->
					JsonErrors.escribir(respuesta, HttpStatus.UNAUTHORIZED, "SIN_SESION", "Ingresa para continuar."))
				.accessDeniedHandler((peticion, respuesta, error) -> {
					if (error instanceof CsrfException) {
						JsonErrors.escribir(respuesta, HttpStatus.FORBIDDEN, "CSRF", "La página venció. Recárgala e intenta de nuevo.");
					} else {
						JsonErrors.escribir(respuesta, HttpStatus.FORBIDDEN, "SIN_PERMISO", "No tienes permiso para esta acción.");
					}
				}))
			.build();
	}

	@Bean
	CookieCsrfTokenRepository csrf() {
		CookieCsrfTokenRepository repositorio = CookieCsrfTokenRepository.withHttpOnlyFalse();
		repositorio.setCookieCustomizer(cookie -> cookie.sameSite("Lax"));
		return repositorio;
	}

	@Bean
	SecurityContextRepository contextos() {
		return new HttpSessionSecurityContextRepository();
	}

	@Bean
	PasswordEncoder codificador() {
		return new BCryptPasswordEncoder();
	}
}
