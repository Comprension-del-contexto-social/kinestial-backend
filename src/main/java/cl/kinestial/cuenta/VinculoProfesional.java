package cl.kinestial.cuenta;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Une a un especialista con una institución. Se desactiva, pero nunca se borra: conserva la autoría. */
@Entity
@Table(schema = "identidad")
public class VinculoProfesional {

	@Id
	private UUID id;
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private Cuenta cuenta;
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private Institucion institucion;
	private String especialidad;
	private boolean activo;
	private Instant creadoEn;
	private Instant revocadoEn;

	protected VinculoProfesional() {
	}

	public VinculoProfesional(Cuenta cuenta, Institucion institucion, String especialidad, Instant ahora) {
		this.id = UUID.randomUUID();
		this.cuenta = cuenta;
		this.institucion = institucion;
		this.especialidad = especialidad;
		this.activo = true;
		this.creadoEn = ahora;
	}

	public void revocar(Instant ahora) {
		this.activo = false;
		this.revocadoEn = ahora;
	}

	public UUID getId() {
		return id;
	}

	public Cuenta getCuenta() {
		return cuenta;
	}

	public Institucion getInstitucion() {
		return institucion;
	}

	public String getEspecialidad() {
		return especialidad;
	}

	public String getNombre() {
		return getCuenta().getNombre();
	}
}
