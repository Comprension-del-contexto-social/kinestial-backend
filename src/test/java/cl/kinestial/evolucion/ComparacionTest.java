package cl.kinestial.evolucion;

import static org.assertj.core.api.Assertions.assertThat;

import cl.kinestial.evolucion.Comparacion.Medida;
import cl.kinestial.evolucion.Comparacion.Variacion;
import cl.kinestial.paciente.ConfiguracionClinica.Datos;
import cl.kinestial.paciente.Rango;
import java.time.Instant;
import java.util.List;
import java.util.stream.DoubleStream;
import org.junit.jupiter.api.Test;

/** Los mismos casos que prueba el frontend con su simulador, más los bordes. */
class ComparacionTest {

	private static final Datos CONFIGURACION = new Datos(new Rango(0.0, 120.0), 3, 2, 8, 30, true, 2.0, 0.4, 300);

	private static Medida medida(double maximo, double minimo) {
		return new Medida(Instant.parse("2026-12-28T10:00:00Z"), true, maximo, minimo, 5);
	}

	private static Comparacion.Avisos avisos(double... maximos) {
		return Comparacion.avisos(DoubleStream.of(maximos).mapToObj(m -> medida(m, 3)).toList(), CONFIGURACION);
	}

	@Test
	void bajoCincoGradosNoInformaLaDiferenciaYConCincoExactosSi() {
		assertThat(Comparacion.variacion(medida(80, 3), medida(75.1, 3))).isEqualTo(new Variacion(false, null, 5));
		assertThat(Comparacion.variacion(medida(89.1, 3), medida(84.1, 3))).isEqualTo(new Variacion(true, 5.0, 5));
		assertThat(Comparacion.variacion(medida(84.1, 3), medida(89.1, 3))).isEqualTo(new Variacion(true, -5.0, 5));
	}

	@Test
	void sinCambioComparaLasTresUltimasConLaAnteriorAEllas() {
		assertThat(avisos(80, 82, 79, 83).estancamiento().activo()).isTrue();
		assertThat(avisos(82, 79, 83).estancamiento().activo()).isFalse();
		assertThat(avisos(80, 82, 79, 85).estancamiento().activo()).isFalse();
	}

	@Test
	void unAumentoLentoDeCuatroGradosNoEsFaltaDeCambio() {
		assertThat(avisos(80, 84, 88, 92).estancamiento().activo()).isFalse();
	}

	@Test
	void disminucionExigeQueLasDosUltimasQuedenCincoGradosPorDebajo() {
		assertThat(avisos(90, 84, 83).retrocesoSostenido().activo()).isTrue();
		assertThat(avisos(90, 85, 85).retrocesoSostenido().activo()).isTrue();
		assertThat(avisos(90, 84, 87).retrocesoSostenido().activo()).isFalse();
		assertThat(avisos(84, 83).retrocesoSostenido().activo()).isFalse();
	}

	@Test
	void rangoObjetivoConDosSesionesYToleranciaDeCincoGrados() {
		assertThat(avisos(116, 118).rangoObjetivoAlcanzado()).isTrue();
		assertThat(avisos(115, 115).rangoObjetivoAlcanzado()).isTrue();
		assertThat(avisos(114.9, 118).rangoObjetivoAlcanzado()).isFalse();
		assertThat(avisos(118).rangoObjetivoAlcanzado()).isFalse();
		assertThat(Comparacion.avisos(List.of(medida(118, 5.1), medida(118, 3)), CONFIGURACION).rangoObjetivoAlcanzado()).isFalse();
		assertThat(Comparacion.avisos(List.of(medida(118, 3), medida(118, 3)), Datos.INICIALES).rangoObjetivoAlcanzado()).isFalse();
	}

	@Test
	void sinSesionesNoHayAvisos() {
		assertThat(avisos()).isEqualTo(new Comparacion.Avisos(new Comparacion.Aviso(false, 3), new Comparacion.Aviso(false, 2), false));
	}

	@Test
	void laAdherenciaCuentaLasSesionesDelPeriodoCompletasONo() {
		Instant ahora = Instant.parse("2026-12-28T12:00:00Z");
		List<Medida> sesiones = List.of(
			new Medida(Instant.parse("2026-11-01T10:00:00Z"), true, 80, 3, 5),
			new Medida(Instant.parse("2026-11-28T12:00:00Z"), true, 80, 3, 5),
			new Medida(Instant.parse("2026-12-10T10:00:00Z"), false, 80, 3, 5));
		assertThat(Comparacion.adherencia(sesiones, CONFIGURACION, ahora)).isEqualTo(new Comparacion.Adherencia(2, 8, 30));
	}
}
