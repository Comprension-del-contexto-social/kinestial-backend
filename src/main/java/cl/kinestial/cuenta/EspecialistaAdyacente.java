package cl.kinestial.cuenta;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Mientras no se revoque, el adyacente accede a todos los pacientes del encargado (RF-10). */
@Entity
@Table(schema = "identidad")
public class EspecialistaAdyacente {

	@Id
	private UUID id;
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private VinculoProfesional encargadoVinculo;
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private VinculoProfesional adyacenteVinculo;
	private Instant asignadoEn;
	private Instant revocadoEn;

	protected EspecialistaAdyacente() {
	}

	public EspecialistaAdyacente(VinculoProfesional encargado, VinculoProfesional adyacente, Instant ahora) {
		this.id = UUID.randomUUID();
		this.encargadoVinculo = encargado;
		this.adyacenteVinculo = adyacente;
		this.asignadoEn = ahora;
	}

	public void revocar(Instant ahora) {
		this.revocadoEn = ahora;
	}
}
