package cl.kinestial.sesion;

import cl.kinestial.cuenta.VinculoProfesional;
import cl.kinestial.paciente.MovimientoSeguido;
import cl.kinestial.paciente.MovimientoSeguido.Articulacion;
import cl.kinestial.paciente.MovimientoSeguido.Lado;
import cl.kinestial.paciente.MovimientoSeguido.Movimiento;
import cl.kinestial.paciente.Paciente;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.SecondaryTable;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Una sesión de medición con sus métricas y tramos. Las series van en entidades aparte, para no
 * cargarlas al listar. No se modifica después de guardada.
 */
@Entity
@Table(schema = "movimiento")
@SecondaryTable(name = "metrica_sesion", schema = "movimiento", pkJoinColumns = @PrimaryKeyJoinColumn(name = "sesion_id"))
public class Sesion {

	private static final String METRICAS = "metrica_sesion";
	/** Sobre este porcentaje de señal perdida, la sesión queda incompleta. */
	private static final double SENAL_PERDIDA_MAXIMA = 10;

	@Id
	private UUID id;
	private UUID institucionId;
	private UUID pacienteCodigo;
	private UUID especialistaVinculoId;
	@Enumerated(EnumType.STRING)
	private Articulacion articulacion;
	@Enumerated(EnumType.STRING)
	private Movimiento movimiento;
	@Enumerated(EnumType.STRING)
	private Lado lado;
	private Instant inicio;
	private Instant fin;
	private int repeticionesIndicadas;
	private boolean conSensor;
	private boolean completa;
	private String versionAlgoritmo;
	private double incertidumbreGrados;
	@JdbcTypeCode(SqlTypes.JSON)
	private CuerpoSesion.Parametros parametros;
	private Instant recibidaEn;

	@Column(table = METRICAS)
	private double anguloMaximo;
	@Column(table = METRICAS)
	private double anguloMinimo;
	@Column(table = METRICAS)
	private double velocidadMedia;
	@Column(table = METRICAS)
	private int repeticionesDetectadas;
	@Column(table = METRICAS)
	private double senalPerdida;
	@Column(table = METRICAS)
	private long duracionMs;
	@Column(table = METRICAS)
	private Double velocidadMediaSensor;
	@Column(table = METRICAS)
	private Long tiempoEnMovimientoMs;

	@ElementCollection
	@CollectionTable(schema = "movimiento", name = "tramo_dificultad", joinColumns = @JoinColumn(name = "sesion_id"))
	private List<TramoDificultad> tramos = new ArrayList<>();

	protected Sesion() {
	}

	public Sesion(UUID id, Paciente paciente, VinculoProfesional especialista, CuerpoSesion c, Instant ahora) {
		this.id = id;
		this.institucionId = paciente.getInstitucion().getId();
		this.pacienteCodigo = paciente.getCodigoInterno();
		this.especialistaVinculoId = especialista.getId();
		this.articulacion = c.articulacion();
		this.movimiento = c.movimiento();
		this.lado = c.lado();
		this.inicio = c.inicio();
		this.fin = c.fin();
		this.repeticionesIndicadas = c.repeticionesIndicadas();
		this.conSensor = c.inercial() != null;
		this.versionAlgoritmo = c.versionAlgoritmo();
		this.incertidumbreGrados = c.parametros().incertidumbre();
		this.parametros = c.parametros();
		this.recibidaEn = ahora;
		CuerpoSesion.Metricas m = c.metricas();
		this.anguloMaximo = m.anguloMaximo();
		this.anguloMinimo = m.anguloMinimo();
		this.velocidadMedia = m.velocidadMedia();
		this.repeticionesDetectadas = m.repeticionesDetectadas();
		this.senalPerdida = m.senalPerdida();
		this.duracionMs = m.duracionMs();
		this.velocidadMediaSensor = m.velocidadMediaSensor();
		this.tiempoEnMovimientoMs = m.tiempoEnMovimientoMs();
		this.completa = repeticionesDetectadas >= repeticionesIndicadas && senalPerdida <= SENAL_PERDIDA_MAXIMA;
		c.tramos().forEach(t -> tramos.add(new TramoDificultad(t)));
	}

	public CuerpoSesion.Metricas metricas() {
		return new CuerpoSesion.Metricas(anguloMaximo, anguloMinimo, velocidadMedia, repeticionesDetectadas, senalPerdida,
			duracionMs, velocidadMediaSensor, tiempoEnMovimientoMs);
	}

	public MovimientoSeguido seguido() {
		return new MovimientoSeguido(articulacion, movimiento, lado);
	}

	public UUID getId() {
		return id;
	}

	public UUID getPacienteCodigo() {
		return pacienteCodigo;
	}

	public UUID getEspecialistaVinculoId() {
		return especialistaVinculoId;
	}

	public Instant getInicio() {
		return inicio;
	}

	public Instant getFin() {
		return fin;
	}

	public int getRepeticionesIndicadas() {
		return repeticionesIndicadas;
	}

	public boolean isConSensor() {
		return conSensor;
	}

	public boolean isCompleta() {
		return completa;
	}

	public String getVersionAlgoritmo() {
		return versionAlgoritmo;
	}

	public double getIncertidumbreGrados() {
		return incertidumbreGrados;
	}

	public CuerpoSesion.Parametros getParametros() {
		return parametros;
	}

	public double getAnguloMaximo() {
		return anguloMaximo;
	}

	public double getAnguloMinimo() {
		return anguloMinimo;
	}

	public int getRepeticionesDetectadas() {
		return repeticionesDetectadas;
	}

	public List<TramoDificultad> getTramos() {
		return tramos;
	}
}
