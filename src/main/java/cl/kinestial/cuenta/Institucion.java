package cl.kinestial.cuenta;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/** Frontera de aislamiento: los datos de una institución no se ven desde otra (RNF-03). */
@Entity
@Table(schema = "identidad")
public class Institucion {

	@Id
	private UUID id;
	private String nombre;

	protected Institucion() {
	}

	public Institucion(String nombre) {
		this.id = UUID.randomUUID();
		this.nombre = nombre;
	}

	public UUID getId() {
		return id;
	}

	public String getNombre() {
		return nombre;
	}
}
