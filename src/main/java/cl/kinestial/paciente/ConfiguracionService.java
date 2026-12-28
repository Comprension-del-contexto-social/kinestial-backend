package cl.kinestial.paciente;

import cl.kinestial.cuenta.CuentaAutenticada;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class ConfiguracionService {

	record Cambio(String parametro, Object anterior, Object nuevo) {
	}

	record Version(int version, String autor, String especialidad, Instant fecha, List<Cambio> cambios) {
	}

	record Historial(ConfiguracionClinica.Datos vigente, List<Version> historial) {
	}

	private final AccesoPacientes acceso;
	private final ConfiguracionRepository configuraciones;
	private final Clock reloj;

	ConfiguracionService(AccesoPacientes acceso, ConfiguracionRepository configuraciones, Clock reloj) {
		this.acceso = acceso;
		this.configuraciones = configuraciones;
		this.reloj = reloj;
	}

	/** Crea una versión solo si algo cambió. La restricción única detiene dos cambios simultáneos. */
	@Transactional
	ConfiguracionClinica.Datos guardar(CuentaAutenticada cuenta, UUID pacienteId, ConfiguracionClinica.Datos datos) {
		var quien = acceso.acceder(cuenta, pacienteId);
		ConfiguracionClinica vigente = configuraciones.vigente(quien.paciente());
		var nueva = new ConfiguracionClinica(quien.paciente(), vigente.getVersion() + 1, vigente.seguido(), datos,
			quien.vinculo(), reloj.instant());
		if (!nueva.datos().equals(vigente.datos())) {
			configuraciones.save(nueva);
		}
		return nueva.datos();
	}

	@Transactional(readOnly = true)
	Historial historial(CuentaAutenticada cuenta, UUID pacienteId) {
		acceso.acceder(cuenta, pacienteId);
		List<ConfiguracionClinica> versiones = configuraciones.versiones(pacienteId);
		List<Version> historial = new ArrayList<>();
		ConfiguracionClinica.Datos anterior = null;
		for (ConfiguracionClinica c : versiones) {
			var autor = c.getAutorVinculo();
			historial.addFirst(new Version(c.getVersion(), autor.getNombre(), autor.getEspecialidad(), c.getCreadaEn(),
				anterior == null ? List.of() : cambios(anterior, c.datos())));
			anterior = c.datos();
		}
		return new Historial(anterior, historial);
	}

	private static List<Cambio> cambios(ConfiguracionClinica.Datos antes, ConfiguracionClinica.Datos ahora) {
		List<Cambio> cambios = new ArrayList<>();
		for (var campo : ConfiguracionClinica.Datos.class.getRecordComponents()) {
			try {
				Object anterior = campo.getAccessor().invoke(antes);
				Object nuevo = campo.getAccessor().invoke(ahora);
				if (!Objects.equals(anterior, nuevo)) {
					cambios.add(new Cambio(campo.getName(), anterior, nuevo));
				}
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		}
		return cambios;
	}
}
