package cl.kinestial.evolucion;

import cl.kinestial.paciente.ConfiguracionClinica;
import cl.kinestial.paciente.Rango;
import cl.kinestial.sesion.Sesion;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.function.DoublePredicate;

/** Comparación entre sesiones (arquitectura.md, 4.5). Describe diferencias medidas; no las interpreta (RNF-06). */
public final class Comparacion {

	/** Si no es detectable, `diferencia` no se envía: así no se puede mostrar por error (RNF-01). */
	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record Variacion(boolean detectable, Double diferencia, double incertidumbre) {
	}

	public record Aviso(boolean activo, int umbral) {
	}

	public record Avisos(Aviso estancamiento, Aviso retrocesoSostenido, boolean rangoObjetivoAlcanzado) {
	}

	public record Adherencia(int realizadas, int indicadas, int periodoDias) {
	}

	public record Medida(Instant fecha, boolean completa, double anguloMaximo, double anguloMinimo, double incertidumbre) {

		public static Medida de(Sesion s) {
			return new Medida(s.getInicio(), s.isCompleta(), s.getAnguloMaximo(), s.getAnguloMinimo(), s.getIncertidumbreGrados());
		}
	}

	private Comparacion() {
	}

	public static Variacion variacion(Medida actual, Medida anterior) {
		double cambio = diferencia(actual.anguloMaximo, anterior.anguloMaximo);
		boolean detectable = Math.abs(cambio) >= actual.incertidumbre;
		return new Variacion(detectable, detectable ? cambio : null, actual.incertidumbre);
	}

	/** `completas` va de la más antigua a la más reciente, sin las sesiones incompletas (T14). */
	public static Avisos avisos(List<Medida> completas, ConfiguracionClinica.Datos c) {
		double margen = completas.isEmpty() ? 0 : completas.getLast().incertidumbre;
		return new Avisos(
			new Aviso(cumplenUltimas(completas, c.sesionesSinCambio(), cambio -> Math.abs(cambio) < margen), c.sesionesSinCambio()),
			new Aviso(cumplenUltimas(completas, c.sesionesConDisminucion(), cambio -> cambio <= -margen), c.sesionesConDisminucion()),
			rangoAlcanzado(completas, c.rangoObjetivo(), margen));
	}

	/** Cuenta también las sesiones incompletas (T14). */
	public static Adherencia adherencia(List<Medida> sesiones, ConfiguracionClinica.Datos c, Instant ahora) {
		Instant desde = ahora.minus(Duration.ofDays(c.periodoAdherenciaDias()));
		int realizadas = (int) sesiones.stream().filter(s -> !s.fecha.isBefore(desde)).count();
		return new Adherencia(realizadas, c.sesionesIndicadas(), c.periodoAdherenciaDias());
	}

	/** Las últimas `n` cumplen la condición frente a la sesión anterior a ellas (T13). */
	private static boolean cumplenUltimas(List<Medida> completas, int n, DoublePredicate condicion) {
		int referencia = completas.size() - n - 1;
		return referencia >= 0 && completas.subList(referencia + 1, completas.size()).stream()
			.allMatch(s -> condicion.test(diferencia(s.anguloMaximo, completas.get(referencia).anguloMaximo)));
	}

	private static boolean rangoAlcanzado(List<Medida> completas, Rango rango, double margen) {
		return rango != null && completas.size() >= 2 && completas.subList(completas.size() - 2, completas.size()).stream()
			.allMatch(s -> s.anguloMaximo >= rango.maximo() - margen && s.anguloMinimo <= rango.minimo() + margen);
	}

	/** Se redondea a un decimal, el de los ángulos guardados: 89,1 menos 84,1 no da 5 exacto en binario. */
	private static double diferencia(double a, double b) {
		return Math.round((a - b) * 10) / 10.0;
	}
}
