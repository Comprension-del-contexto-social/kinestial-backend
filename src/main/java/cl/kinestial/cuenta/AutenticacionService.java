package cl.kinestial.cuenta;

import cl.kinestial.comun.Rechazo;
import cl.kinestial.paciente.PacienteRepository;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class AutenticacionService {

	enum Rol { ESPECIALISTA, PACIENTE }

	/** `especialidad` e `institucion` solo van para especialistas. */
	@JsonInclude(JsonInclude.Include.NON_NULL)
	record Usuario(String nombre, Rol rol, String especialidad, String institucion) {
	}

	record Ingreso(CuentaAutenticada cuenta, Usuario usuario) {
	}

	private final CuentaRepository cuentas;
	private final VinculoRepository vinculos;
	private final PacienteRepository pacientes;
	private final PasswordEncoder codificador;
	private final LimitadorIntentos limitador;
	/** Se compara contra este cuando el RUT no sirve, para que la respuesta tarde lo mismo. */
	private final String hashSenuelo;

	AutenticacionService(CuentaRepository cuentas, VinculoRepository vinculos, PacienteRepository pacientes,
			PasswordEncoder codificador, LimitadorIntentos limitador) {
		this.cuentas = cuentas;
		this.vinculos = vinculos;
		this.pacientes = pacientes;
		this.codificador = codificador;
		this.limitador = limitador;
		this.hashSenuelo = codificador.encode(UUID.randomUUID().toString());
	}

	/** Un solo error para todos los casos, incluidas las cuentas pendientes, bloqueadas o frenadas (T25). */
	@Transactional(readOnly = true)
	Ingreso ingresar(String rut, String contrasena, String origen) {
		Optional<Cuenta> cuenta = Rut.esValido(rut) ? cuentas.findByRut(rut) : Optional.empty();
		String hash = cuenta.map(Cuenta::getHashContrasena).orElse(hashSenuelo);
		boolean coincide = codificador.matches(contrasena == null ? "" : contrasena, hash);
		String clave = origen + "|" + (Rut.esValido(rut) ? rut : "");
		Optional<Ingreso> ingreso = cuenta
			.filter(c -> coincide && !limitador.detenido(clave))
			.flatMap(c -> usuario(c.getId()).map(u -> new Ingreso(new CuentaAutenticada(c.getId(), c.getVersionAcceso()), u)));
		if (ingreso.isEmpty()) {
			limitador.fallo(clave);
			throw new Rechazo(HttpStatus.UNAUTHORIZED, "CREDENCIALES", "RUT o contraseña incorrectos.");
		}
		limitador.acierto(clave);
		return ingreso.get();
	}

	@Transactional(readOnly = true)
	Usuario yo(CuentaAutenticada cuenta) {
		return usuario(cuenta.cuentaId())
			.orElseThrow(() -> new Rechazo(HttpStatus.UNAUTHORIZED, "SIN_SESION", "Ingresa para continuar."));
	}

	private Optional<Usuario> usuario(UUID cuentaId) {
		return vinculos.activoDe(cuentaId)
			.map(v -> new Usuario(v.getNombre(), Rol.ESPECIALISTA, v.getEspecialidad(), v.getInstitucion().getNombre()))
			.or(() -> pacientes.deCuenta(cuentaId).map(p -> new Usuario(p.getCuenta().getNombre(), Rol.PACIENTE, null, null)));
	}
}
