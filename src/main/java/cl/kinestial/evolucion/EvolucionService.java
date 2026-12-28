package cl.kinestial.evolucion;

import cl.kinestial.cuenta.CuentaAutenticada;
import cl.kinestial.evolucion.Comparacion.Medida;
import cl.kinestial.evolucion.Comparacion.Variacion;
import cl.kinestial.paciente.AccesoPacientes;
import cl.kinestial.paciente.ConfiguracionClinica;
import cl.kinestial.paciente.ConfiguracionRepository;
import cl.kinestial.paciente.MovimientoSeguido.Articulacion;
import cl.kinestial.paciente.MovimientoSeguido.Lado;
import cl.kinestial.paciente.MovimientoSeguido.Movimiento;
import cl.kinestial.paciente.Paciente;
import cl.kinestial.paciente.Rango;
import cl.kinestial.paciente.RegistroAcceso;
import cl.kinestial.sesion.ResumenSesion;
import cl.kinestial.sesion.ResumenSesion.MedicionAngular;
import cl.kinestial.sesion.ResumenSesion.Repeticiones;
import cl.kinestial.sesion.ResumenSesion.TramoAgrupado;
import cl.kinestial.sesion.Sesion;
import cl.kinestial.sesion.SesionRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EvolucionService {

	/** `variacion` es null en las incompletas y en la primera completa. */
	public record SesionEvolucion(UUID id, Instant fecha, boolean completa, Repeticiones repeticiones,
			MedicionAngular anguloMaximo, Variacion variacion, List<TramoAgrupado> tramos) {
	}

	record Basal(UUID sesionId, MedicionAngular anguloMaximo) {
	}

	record Evolucion(Articulacion articulacion, Movimiento movimiento, Lado lado, Rango rangoObjetivo,
			List<SesionEvolucion> sesiones, Basal basal, Comparacion.Avisos avisos, Comparacion.Adherencia adherencia) {
	}

	private final AccesoPacientes acceso;
	private final ConfiguracionRepository configuraciones;
	private final SesionRepository sesiones;
	private final Clock reloj;

	EvolucionService(AccesoPacientes acceso, ConfiguracionRepository configuraciones, SesionRepository sesiones, Clock reloj) {
		this.acceso = acceso;
		this.configuraciones = configuraciones;
		this.sesiones = sesiones;
		this.reloj = reloj;
	}

	@Transactional
	Evolucion evolucion(CuentaAutenticada cuenta, UUID pacienteId) {
		var quien = acceso.acceder(cuenta, pacienteId);
		acceso.registrar(quien, RegistroAcceso.Accion.VER_EVOLUCION);
		ConfiguracionClinica configuracion = configuraciones.vigente(quien.paciente());
		var seguido = configuracion.seguido();
		List<Sesion> todas = sesionesDe(quien.paciente());
		List<SesionEvolucion> conVariacion = conVariacion(todas);
		Basal basal = conVariacion.stream().filter(SesionEvolucion::completa).findFirst()
			.map(s -> new Basal(s.id(), s.anguloMaximo())).orElse(null);
		var completas = todas.stream().filter(Sesion::isCompleta).map(Medida::de).toList();
		return new Evolucion(seguido.articulacion(), seguido.movimiento(), seguido.lado(), configuracion.datos().rangoObjetivo(),
			conVariacion, basal, Comparacion.avisos(completas, configuracion.datos()), adherencia(todas, configuracion.datos()));
	}

	public List<Sesion> sesionesDe(Paciente paciente) {
		return sesiones.findByPacienteCodigoOrderByInicioAscIdAsc(paciente.getCodigoInterno());
	}

	public Comparacion.Adherencia adherencia(List<Sesion> todas, ConfiguracionClinica.Datos configuracion) {
		return Comparacion.adherencia(todas.stream().map(Medida::de).toList(), configuracion, reloj.instant());
	}

	/** Cada sesión completa se compara con la completa anterior. */
	public static List<SesionEvolucion> conVariacion(List<Sesion> todas) {
		List<SesionEvolucion> resultado = new ArrayList<>();
		Medida anterior = null;
		for (Sesion s : todas) {
			Medida actual = Medida.de(s);
			Variacion variacion = s.isCompleta() && anterior != null ? Comparacion.variacion(actual, anterior) : null;
			if (s.isCompleta()) {
				anterior = actual;
			}
			resultado.add(new SesionEvolucion(s.getId(), s.getInicio(), s.isCompleta(), ResumenSesion.repeticiones(s),
				ResumenSesion.anguloMaximo(s), variacion, ResumenSesion.agrupar(s)));
		}
		return resultado;
	}
}
