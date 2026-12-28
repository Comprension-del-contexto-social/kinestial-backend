package cl.kinestial.paciente;

import cl.kinestial.comun.Rechazo;
import cl.kinestial.cuenta.CuentaAutenticada;
import cl.kinestial.cuenta.VinculoProfesional;
import cl.kinestial.cuenta.VinculoRepository;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Única puerta a una ficha: resuelve quién pregunta y comprueba el permiso en cada petición. */
@Component
public class AccesoPacientes {

	/** El especialista que hace la petición y la ficha a la que puede acceder. */
	public record Acceso(VinculoProfesional vinculo, Paciente paciente) {

		public boolean esEncargado() {
			return paciente.esEncargado(vinculo);
		}
	}

	private final VinculoRepository vinculos;
	private final PacienteRepository pacientes;
	private final RegistroAccesoRepository registro;
	private final Clock reloj;

	AccesoPacientes(VinculoRepository vinculos, PacienteRepository pacientes, RegistroAccesoRepository registro, Clock reloj) {
		this.vinculos = vinculos;
		this.pacientes = pacientes;
		this.registro = registro;
		this.reloj = reloj;
	}

	public VinculoProfesional vinculo(CuentaAutenticada cuenta) {
		return vinculos.activoDe(cuenta.cuentaId()).orElseThrow(Rechazo::sinPermiso);
	}

	public Acceso acceder(CuentaAutenticada cuenta, UUID pacienteId) {
		VinculoProfesional vinculo = vinculo(cuenta);
		return new Acceso(vinculo, pacientes.accesible(pacienteId, vinculo).orElseThrow(Rechazo::noExiste));
	}

	/** Deja constancia de quién vio qué (RNF-07). */
	public void registrar(Acceso acceso, RegistroAcceso.Accion accion) {
		registro.save(new RegistroAcceso(acceso.vinculo(), acceso.paciente(), accion, reloj.instant()));
	}

	public Paciente propia(CuentaAutenticada cuenta) {
		return pacientes.deCuenta(cuenta.cuentaId()).orElseThrow(Rechazo::noExiste);
	}
}
