package cl.kinestial.sesion;

import cl.kinestial.comun.Rechazo;
import cl.kinestial.paciente.MovimientoSeguido;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.function.ToDoubleFunction;

/** Comprueba el formato y los límites de una sesión. No recalcula: las métricas del navegador son las oficiales (T5). */
final class ValidadorSesion {

	private static final int PUNTOS = 22;
	/** Un punto puede quedar algo fuera de la imagen, pero no a cualquier distancia. */
	private static final double FUERA_DE_IMAGEN = 100;
	private static final double PIXELES = 1_000_000;
	private static final double SENSOR = 100_000;
	private static final double TIEMPO = Duration.ofDays(1).toMillis();

	private ValidadorSesion() {
	}

	static void validar(CuerpoSesion s, MovimientoSeguido seguido, Instant ahora) {
		exigir(seguido.equals(new MovimientoSeguido(s.articulacion(), s.movimiento(), s.lado())),
			"La sesión no corresponde al movimiento de la ficha.");
		exigir(s.inicio() != null && s.fin() != null && !s.fin().isBefore(s.inicio())
			&& s.inicio().isAfter(Instant.parse("2020-01-01T00:00:00Z")) && s.fin().isBefore(ahora.plus(Duration.ofDays(1))),
			"Las fechas de la sesión no son válidas.");
		exigir(entre(s.repeticionesIndicadas(), 1, 50), "Las repeticiones indicadas no son válidas.");
		exigir(s.versionAlgoritmo() != null && s.versionAlgoritmo().matches("[0-9]{1,4}(\\.[0-9]{1,4}){2}"),
			"La versión del algoritmo no es válida.");
		parametros(s.parametros());
		metricas(s.metricas(), s.inercial() != null);

		serie(s.puntos(), CuerpoSesion.FotogramaPuntos::t);
		for (var f : s.puntos()) {
			exigir(f.p() != null && f.p().length == PUNTOS, "Un fotograma no tiene los 22 puntos.");
			for (double[] p : f.p()) {
				exigir(finitos(p, 3, FUERA_DE_IMAGEN) && p[2] >= 0 && p[2] <= 1, "Un punto corporal no es válido.");
			}
		}
		serie(s.reconstruccion(), CuerpoSesion.Fotograma::t);
		for (var f : s.reconstruccion()) {
			exigir(f.vertices() != null && f.vertices().length == 3 && f.valido() != null, "La reconstrucción no es válida.");
			for (double[] v : f.vertices()) {
				exigir(finitos(v, 2, PIXELES), "La reconstrucción no es válida.");
			}
			exigir(f.valido() ? entre(f.angulo(), 0, 180) : f.angulo() == null, "Un ángulo está fuera de rango.");
		}
		if (s.inercial() != null) {
			serie(s.inercial(), CuerpoSesion.Muestra::t);
			for (var m : s.inercial()) {
				exigir(entre(m.ms(), 0, 1e13) && finitos(m.acel(), 3, SENSOR) && finitos(m.giro(), 3, SENSOR) && m.mov() != null,
					"Una muestra del sensor no es válida.");
			}
		}
		exigir(s.tramos() != null && s.tramos().size() <= 50 * 18 * 2, "Los tramos no son válidos.");
		for (var t : s.tramos()) {
			exigir(t != null && entre(t.repeticion(), 1, 1000) && entre(t.desde(), 0, 170) && t.desde() % 10 == 0
				&& t.hasta() != null && t.hasta() == t.desde() + 10 && t.criterio() != null && entre(t.tiempoMs(), 0, TIEMPO),
				"Los tramos no son válidos.");
		}
	}

	private static void parametros(CuerpoSesion.Parametros p) {
		exigir(p != null && p.camara() != null && entre(p.camara().ancho(), 1, 10_000) && entre(p.camara().alto(), 1, 10_000)
			&& entre(p.camara().fps(), 1, 240) && p.rangoObjetivo() != null && p.rangoObjetivo().esValido()
			&& entre(p.anguloReposo(), 0, 180) && entre(p.factorPermanencia(), 0, 1000) && entre(p.factorVelocidad(), 0, 1000)
			&& entre(p.duracionMinimaTramoMs(), 0, TIEMPO) && entre(p.visibilidadMinima(), 0, 1)
			&& entre(p.ventanaSuavizado(), 1, 1000) && entre(p.umbralInicioRepeticion(), 0, 180)
			&& entre(p.umbralFinRepeticion(), 0, 180) && entre(p.corteSenalMs(), 0, TIEMPO)
			&& entre(p.correccionCamaraMs(), -TIEMPO, TIEMPO) && entre(p.incertidumbre(), 0.1, 90),
			"Los parámetros de la medición no son válidos.");
	}

	private static void metricas(CuerpoSesion.Metricas m, boolean conSensor) {
		exigir(m != null && entre(m.anguloMaximo(), 0, 180) && entre(m.anguloMinimo(), 0, 180)
			&& entre(m.velocidadMedia(), -SENSOR, SENSOR) && entre(m.repeticionesDetectadas(), 0, 1000)
			&& entre(m.senalPerdida(), 0, 100) && entre(m.duracionMs(), 0, TIEMPO)
			&& (m.velocidadMediaSensor() == null || conSensor && entre(m.velocidadMediaSensor(), 0, SENSOR))
			&& (m.tiempoEnMovimientoMs() == null || conSensor && entre(m.tiempoEnMovimientoMs(), 0, TIEMPO)),
			"Las métricas no son válidas.");
	}

	/** No puede estar vacía ni retroceder en el tiempo. */
	private static <T> void serie(List<T> serie, ToDoubleFunction<T> tiempo) {
		exigir(serie != null && !serie.isEmpty(), "La sesión no tiene mediciones.");
		double anterior = 0;
		for (T elemento : serie) {
			exigir(elemento != null, "La sesión no tiene mediciones.");
			double t;
			try {
				t = tiempo.applyAsDouble(elemento);
			} catch (NullPointerException sinTiempo) {
				throw Rechazo.invalido("Las marcas de tiempo no son válidas.");
			}
			exigir(t >= anterior && t <= TIEMPO, "Las marcas de tiempo no son válidas.");
			anterior = t;
		}
	}

	private static boolean finitos(double[] valores, int cantidad, double limite) {
		if (valores == null || valores.length != cantidad) {
			return false;
		}
		for (double valor : valores) {
			// Falso también para NaN e infinito.
			if (!(Math.abs(valor) <= limite)) {
				return false;
			}
		}
		return true;
	}

	private static boolean entre(Number valor, double minimo, double maximo) {
		return valor != null && valor.doubleValue() >= minimo && valor.doubleValue() <= maximo;
	}

	private static void exigir(boolean condicion, String mensaje) {
		if (!condicion) {
			throw Rechazo.invalido(mensaje);
		}
	}
}
