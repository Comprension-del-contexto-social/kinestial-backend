package cl.kinestial.panel;

import cl.kinestial.conclusion.ConclusionClinica;
import cl.kinestial.conclusion.ConclusionRepository;
import cl.kinestial.cuenta.CuentaAutenticada;
import cl.kinestial.evolucion.Comparacion;
import cl.kinestial.evolucion.Comparacion.Variacion;
import cl.kinestial.evolucion.EvolucionService;
import cl.kinestial.evolucion.EvolucionService.SesionEvolucion;
import cl.kinestial.paciente.AccesoPacientes;
import cl.kinestial.paciente.ConfiguracionClinica;
import cl.kinestial.paciente.ConfiguracionRepository;
import cl.kinestial.paciente.Paciente;
import cl.kinestial.paciente.Rango;
import cl.kinestial.sesion.ResumenSesion;
import cl.kinestial.sesion.ResumenSesion.MedicionAngular;
import cl.kinestial.sesion.SesionService;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Lo que ve el paciente: solo lo suyo, nunca borradores (RF-08). El panel y el historial traen solo sesiones completas. */
@Service
class PanelService {

	record Conclusion(String autor, String especialidad, Instant fecha, String observacion, String indicaciones) {
	}

	record ConclusionEncargado(String autor, String especialidad, Instant fecha, String observacion, String indicaciones,
			List<Conclusion> adheridas) {
	}

	record UltimaMedicion(Instant fecha, MedicionAngular anguloMaximo, Variacion variacion) {
	}

	record PuntoEvolucion(Instant fecha, MedicionAngular anguloMaximo) {
	}

	/** Si el especialista ocultó la adherencia, la clave no aparece (RF-09). */
	record Panel(ConclusionEncargado conclusionEncargado, List<Conclusion> conclusionesAdyacentes,
			UltimaMedicion ultimaMedicion, List<PuntoEvolucion> evolucion, Rango rangoObjetivo,
			@JsonInclude(JsonInclude.Include.NON_NULL) Comparacion.Adherencia adherencia) {
	}

	record SesionPropia(UUID id, Instant fecha, MedicionAngular anguloMaximo, Variacion variacion) {
	}

	record Historial(List<Conclusion> conclusiones, List<SesionPropia> sesiones, Rango rangoObjetivo) {
	}

	private final AccesoPacientes acceso;
	private final ConclusionRepository conclusiones;
	private final ConfiguracionRepository configuraciones;
	private final EvolucionService evolucion;
	private final SesionService sesiones;

	PanelService(AccesoPacientes acceso, ConclusionRepository conclusiones, ConfiguracionRepository configuraciones,
			EvolucionService evolucion, SesionService sesiones) {
		this.acceso = acceso;
		this.conclusiones = conclusiones;
		this.configuraciones = configuraciones;
		this.evolucion = evolucion;
		this.sesiones = sesiones;
	}

	@Transactional(readOnly = true)
	Panel panel(CuentaAutenticada cuenta) {
		Paciente paciente = acceso.propia(cuenta);
		ConfiguracionClinica.Datos configuracion = configuraciones.vigente(paciente).datos();
		var publicadas = conclusiones.publicadas(paciente);
		var todas = evolucion.sesionesDe(paciente);
		var completas = completas(EvolucionService.conVariacion(todas));

		ConclusionEncargado delEncargado = publicadas.stream().filter(ConclusionClinica::esDelEncargado).findFirst()
			.map(c -> new ConclusionEncargado(c.getAutorVinculo().getNombre(), c.getAutorVinculo().getEspecialidad(),
				c.getFecha(), c.getObservacion(), c.getIndicaciones(),
				publicadas.stream().filter(a -> c.getId().equals(a.getAdheridaAId())).map(PanelService::conclusion).toList()))
			.orElse(null);
		// La más reciente, no adherida, de cada adyacente. Vienen ordenadas de la más nueva a la más antigua.
		Set<UUID> vistos = new HashSet<>();
		List<Conclusion> adyacentes = publicadas.stream()
			.filter(c -> !c.esDelEncargado() && c.getAdheridaAId() == null && vistos.add(c.getAutorVinculo().getId()))
			.map(PanelService::conclusion).toList();
		UltimaMedicion ultima = completas.isEmpty() ? null : new UltimaMedicion(completas.getLast().fecha(),
			completas.getLast().anguloMaximo(), completas.getLast().variacion());
		return new Panel(delEncargado, adyacentes, ultima,
			completas.stream().map(s -> new PuntoEvolucion(s.fecha(), s.anguloMaximo())).toList(), configuracion.rangoObjetivo(),
			configuracion.adherenciaVisible() ? evolucion.adherencia(todas, configuracion) : null);
	}

	@Transactional(readOnly = true)
	Historial historial(CuentaAutenticada cuenta) {
		Paciente paciente = acceso.propia(cuenta);
		var completas = completas(EvolucionService.conVariacion(evolucion.sesionesDe(paciente)));
		return new Historial(conclusiones.publicadas(paciente).stream().map(PanelService::conclusion).toList(),
			completas.reversed().stream().map(s -> new SesionPropia(s.id(), s.fecha(), s.anguloMaximo(), s.variacion())).toList(),
			configuraciones.vigente(paciente).datos().rangoObjetivo());
	}

	@Transactional(readOnly = true)
	ResumenSesion sesion(CuentaAutenticada cuenta, UUID sesionId) {
		return sesiones.verPropia(acceso.propia(cuenta), sesionId);
	}

	private static List<SesionEvolucion> completas(List<SesionEvolucion> todas) {
		return todas.stream().filter(SesionEvolucion::completa).toList();
	}

	private static Conclusion conclusion(ConclusionClinica c) {
		return new Conclusion(c.getAutorVinculo().getNombre(), c.getAutorVinculo().getEspecialidad(), c.getFecha(),
			c.getObservacion(), c.getIndicaciones());
	}
}
