package cl.kinestial.paciente;

import cl.kinestial.comun.Rechazo;
import cl.kinestial.cuenta.VinculoProfesional;
import cl.kinestial.paciente.MovimientoSeguido.Articulacion;
import cl.kinestial.paciente.MovimientoSeguido.Lado;
import cl.kinestial.paciente.MovimientoSeguido.Movimiento;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Cada cambio crea una versión nueva con autor y fecha; las anteriores no se modifican (RNF-08). */
@Entity
@Table(schema = "identidad")
public class ConfiguracionClinica {

	/** Los parámetros que se ajustan por paciente (arquitectura.md, 4.7). */
	public record Datos(Rango rangoObjetivo, Integer sesionesSinCambio, Integer sesionesConDisminucion,
			Integer sesionesIndicadas, Integer periodoAdherenciaDias, Boolean adherenciaVisible,
			Double factorPermanencia, Double factorVelocidad, Integer duracionMinimaTramoMs) {

		public static final Datos INICIALES = new Datos(null, 3, 2, 8, 30, true, 2.0, 0.4, 300);

		void validar() {
			if (rangoObjetivo != null && !rangoObjetivo.esValido()) {
				throw Rechazo.invalido("El rango objetivo debe estar entre 0° y 180°.");
			}
			boolean admitidos = entre(sesionesSinCambio, 1, 50) && entre(sesionesConDisminucion, 1, 50)
				&& entre(sesionesIndicadas, 1, 200) && entre(periodoAdherenciaDias, 1, 365) && adherenciaVisible != null
				&& entre(factorPermanencia, 1, 20) && entre(factorVelocidad, 0.01, 1) && entre(duracionMinimaTramoMs, 50, 10_000);
			if (!admitidos) {
				throw Rechazo.invalido("Hay un parámetro de la configuración fuera de rango.");
			}
		}

		private static boolean entre(Number valor, double minimo, double maximo) {
			return valor != null && valor.doubleValue() >= minimo && valor.doubleValue() <= maximo;
		}
	}

	@Id
	private UUID id;
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private Paciente paciente;
	private int version;
	@Enumerated(EnumType.STRING)
	private Articulacion articulacion;
	@Enumerated(EnumType.STRING)
	private Movimiento movimiento;
	@Enumerated(EnumType.STRING)
	private Lado lado;
	private Double rangoObjetivoMinimo;
	private Double rangoObjetivoMaximo;
	private int sesionesSinCambio;
	private int sesionesConDisminucion;
	private int sesionesIndicadas;
	private int periodoAdherenciaDias;
	private boolean adherenciaVisible;
	private double factorPermanencia;
	private double factorVelocidad;
	private int duracionMinimaTramoMs;
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private VinculoProfesional autorVinculo;
	private Instant creadaEn;

	protected ConfiguracionClinica() {
	}

	public ConfiguracionClinica(Paciente paciente, int version, MovimientoSeguido seguido, Datos datos,
			VinculoProfesional autor, Instant ahora) {
		datos.validar();
		this.id = UUID.randomUUID();
		this.paciente = paciente;
		this.version = version;
		this.articulacion = seguido.articulacion();
		this.movimiento = seguido.movimiento();
		this.lado = seguido.lado();
		if (datos.rangoObjetivo() != null) {
			this.rangoObjetivoMinimo = datos.rangoObjetivo().minimo();
			this.rangoObjetivoMaximo = datos.rangoObjetivo().maximo();
		}
		this.sesionesSinCambio = datos.sesionesSinCambio();
		this.sesionesConDisminucion = datos.sesionesConDisminucion();
		this.sesionesIndicadas = datos.sesionesIndicadas();
		this.periodoAdherenciaDias = datos.periodoAdherenciaDias();
		this.adherenciaVisible = datos.adherenciaVisible();
		this.factorPermanencia = datos.factorPermanencia();
		this.factorVelocidad = datos.factorVelocidad();
		this.duracionMinimaTramoMs = datos.duracionMinimaTramoMs();
		this.autorVinculo = autor;
		this.creadaEn = ahora;
	}

	public Datos datos() {
		Rango rango = rangoObjetivoMinimo == null ? null : new Rango(rangoObjetivoMinimo, rangoObjetivoMaximo);
		return new Datos(rango, sesionesSinCambio, sesionesConDisminucion, sesionesIndicadas, periodoAdherenciaDias,
			adherenciaVisible, factorPermanencia, factorVelocidad, duracionMinimaTramoMs);
	}

	public MovimientoSeguido seguido() {
		return new MovimientoSeguido(articulacion, movimiento, lado);
	}

	public UUID getPacienteId() {
		return paciente.getId();
	}

	public int getVersion() {
		return version;
	}

	public VinculoProfesional getAutorVinculo() {
		return autorVinculo;
	}

	public Instant getCreadaEn() {
		return creadaEn;
	}
}
