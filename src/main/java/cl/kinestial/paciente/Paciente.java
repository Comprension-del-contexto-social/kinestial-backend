package cl.kinestial.paciente;

import cl.kinestial.cuenta.Cuenta;
import cl.kinestial.cuenta.Institucion;
import cl.kinestial.cuenta.VinculoProfesional;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Es la ficha. `codigoInterno` es aleatorio y es lo único que comparte con el esquema `movimiento` (RF-01). */
@Entity
@Table(schema = "identidad")
public class Paciente {

	@Id
	private UUID id;
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private Institucion institucion;
	@OneToOne(fetch = FetchType.LAZY, optional = false)
	private Cuenta cuenta;
	private UUID codigoInterno;
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private VinculoProfesional encargadoVinculo;
	private String contextoClinico;
	private Instant creadoEn;

	protected Paciente() {
	}

	/** Quien registra al paciente queda como su encargado. */
	public Paciente(Cuenta cuenta, VinculoProfesional encargado, String contextoClinico, Instant ahora) {
		this.id = UUID.randomUUID();
		this.institucion = encargado.getInstitucion();
		this.cuenta = cuenta;
		this.codigoInterno = UUID.randomUUID();
		this.encargadoVinculo = encargado;
		this.contextoClinico = contextoClinico;
		this.creadoEn = ahora;
	}

	public boolean esEncargado(VinculoProfesional vinculo) {
		return encargadoVinculo.getId().equals(vinculo.getId());
	}

	public UUID getId() {
		return id;
	}

	public Institucion getInstitucion() {
		return institucion;
	}

	public Cuenta getCuenta() {
		return cuenta;
	}

	public UUID getCodigoInterno() {
		return codigoInterno;
	}

	public String getContextoClinico() {
		return contextoClinico;
	}
}
