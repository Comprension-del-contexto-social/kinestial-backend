package cl.kinestial.sesion;

import cl.kinestial.paciente.MovimientoSeguido.Articulacion;
import cl.kinestial.paciente.MovimientoSeguido.Lado;
import cl.kinestial.paciente.MovimientoSeguido.Movimiento;
import cl.kinestial.paciente.Rango;
import java.time.Instant;
import java.util.List;

/** Una sesión capturada, como la envía y la recupera la web (contrato-api.md, sección 7). Sin campos para imágenes. */
public record CuerpoSesion(Instant inicio, Instant fin, Articulacion articulacion, Movimiento movimiento, Lado lado,
		Integer repeticionesIndicadas, String versionAlgoritmo, Parametros parametros, List<FotogramaPuntos> puntos,
		List<Muestra> inercial, List<Fotograma> reconstruccion, Metricas metricas, List<Tramo> tramos) {

	public record Camara(Integer ancho, Integer alto, Integer fps) {
	}

	public record Parametros(Camara camara, Rango rangoObjetivo, Double anguloReposo, Double factorPermanencia,
			Double factorVelocidad, Integer duracionMinimaTramoMs, Double visibilidadMinima, Integer ventanaSuavizado,
			Double umbralInicioRepeticion, Double umbralFinRepeticion, Double corteSenalMs, Double correccionCamaraMs,
			Double incertidumbre) {
	}

	/** `p` lleva los puntos 11 a 32 de MediaPipe, en orden, como [x, y, visibilidad]. */
	public record FotogramaPuntos(Double t, double[][] p) {
	}

	public record Muestra(Double t, Double ms, double[] acel, double[] giro, Boolean mov) {
	}

	/** Los tres vértices, en píxeles. `angulo` es null si el fotograma no es válido. */
	public record Fotograma(Double t, double[][] vertices, Double angulo, Boolean valido) {
	}

	public record Metricas(Double anguloMaximo, Double anguloMinimo, Double velocidadMedia, Integer repeticionesDetectadas,
			Double senalPerdida, Long duracionMs, Double velocidadMediaSensor, Long tiempoEnMovimientoMs) {
	}

	public enum Criterio { PERMANENCIA, VELOCIDAD, AMBOS }

	public record Tramo(Integer repeticion, Integer desde, Integer hasta, Criterio criterio, Double tiempoMs) {
	}
}
