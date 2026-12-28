package cl.kinestial.paciente;

import cl.kinestial.cuenta.VinculoProfesional;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Solo se agregan filas (RNF-07). */
@Entity
@Table(schema = "identidad")
public class RegistroAcceso {

	public enum Accion { VER_FICHA, VER_EVOLUCION, VER_SESION, RESTABLECER_ACCESO }

	@Id
	private UUID id;
	private UUID institucionId;
	private UUID vinculoId;
	private UUID pacienteId;
	@Enumerated(EnumType.STRING)
	private Accion accion;
	private Instant fechaHora;

	protected RegistroAcceso() {
	}

	RegistroAcceso(VinculoProfesional vinculo, Paciente paciente, Accion accion, Instant ahora) {
		this.id = UUID.randomUUID();
		this.institucionId = vinculo.getInstitucion().getId();
		this.vinculoId = vinculo.getId();
		this.pacienteId = paciente.getId();
		this.accion = accion;
		this.fechaHora = ahora;
	}
}
