package cl.kinestial.sesion;

import cl.kinestial.cuenta.VinculoProfesional;
import cl.kinestial.paciente.MovimientoSeguido.Articulacion;
import cl.kinestial.paciente.MovimientoSeguido.Lado;
import cl.kinestial.paciente.MovimientoSeguido.Movimiento;
import cl.kinestial.paciente.Rango;
import java.time.Instant;
import java.util.List;
import java.util.TreeMap;
import java.util.UUID;

/** Lo que muestran P-08 y P-12. */
public record ResumenSesion(UUID id, Instant fecha, boolean completa, Articulacion articulacion, Movimiento movimiento,
		Lado lado, Repeticiones repeticiones, MedicionAngular anguloMaximo, MedicionAngular anguloMinimo,
		double velocidadMedia, Double velocidadMediaSensor, double senalPerdida, long duracionMs, boolean conSensor,
		String versionAlgoritmo, Especialista especialista, Rango rangoObjetivo, CuerpoSesion.Camara camara,
		List<TramoAgrupado> tramos, List<CuerpoSesion.Fotograma> reconstruccion) {

	/** Todo ángulo que se muestra sale con su incertidumbre (RNF-01). */
	public record MedicionAngular(double valor, double incertidumbre) {
	}

	public record Repeticiones(int indicadas, int detectadas) {
	}

	public record Especialista(String nombre, String especialidad) {
	}

	/** Un segmento marcado, con el número de repeticiones en que apareció. */
	public record TramoAgrupado(int desde, int hasta, int repeticiones) {
	}

	static ResumenSesion de(Sesion s, VinculoProfesional especialista, List<CuerpoSesion.Fotograma> reconstruccion) {
		var m = s.metricas();
		var seguido = s.seguido();
		return new ResumenSesion(s.getId(), s.getInicio(), s.isCompleta(), seguido.articulacion(), seguido.movimiento(),
			seguido.lado(), repeticiones(s), anguloMaximo(s), new MedicionAngular(m.anguloMinimo(), s.getIncertidumbreGrados()),
			m.velocidadMedia(), m.velocidadMediaSensor(), m.senalPerdida(), m.duracionMs(), s.isConSensor(),
			s.getVersionAlgoritmo(), new Especialista(especialista.getNombre(), especialista.getEspecialidad()),
			s.getParametros().rangoObjetivo(), s.getParametros().camara(), agrupar(s), reconstruccion);
	}

	public static Repeticiones repeticiones(Sesion s) {
		return new Repeticiones(s.getRepeticionesIndicadas(), s.getRepeticionesDetectadas());
	}

	public static MedicionAngular anguloMaximo(Sesion s) {
		return new MedicionAngular(s.getAnguloMaximo(), s.getIncertidumbreGrados());
	}

	public static List<TramoAgrupado> agrupar(Sesion s) {
		var porInicio = new TreeMap<Integer, TramoAgrupado>();
		s.getTramos().stream().map(TramoDificultad::comoTramo).forEach(t -> porInicio.merge(t.desde(),
			new TramoAgrupado(t.desde(), t.hasta(), 1),
			(antes, uno) -> new TramoAgrupado(antes.desde(), antes.hasta(), antes.repeticiones() + 1)));
		return List.copyOf(porInicio.values());
	}
}
