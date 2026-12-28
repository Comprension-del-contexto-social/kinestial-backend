package cl.kinestial.cuenta;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Pertenece a la persona. El rol no se guarda: sale de su vínculo activo o de su ficha (T21). */
@Entity
@Table(schema = "identidad")
public class Cuenta {

	public enum Estado { PENDIENTE, ACTIVA, BLOQUEADA }

	@Id
	private UUID id;
	private String rut;
	private String nombre;
	private String hashContrasena;
	@Enumerated(EnumType.STRING)
	private Estado estado;
	private int intentosFallidos;
	/** Cambia con la contraseña: una sesión abierta con la versión anterior deja de servir. */
	private int versionAcceso;
	private Instant creadaEn;

	protected Cuenta() {
	}

	public Cuenta(String rut, String nombre, Instant ahora) {
		this.id = UUID.randomUUID();
		this.rut = rut;
		this.nombre = nombre;
		this.estado = Estado.PENDIENTE;
		this.creadaEn = ahora;
	}

	public void activar(String hashContrasena) {
		this.hashContrasena = hashContrasena;
		this.estado = Estado.ACTIVA;
		this.versionAcceso++;
	}

	public UUID getId() {
		return id;
	}

	public String getRut() {
		return rut;
	}

	public String getNombre() {
		return nombre;
	}

	public String getHashContrasena() {
		return hashContrasena;
	}

	public int getVersionAcceso() {
		return versionAcceso;
	}

	public Estado getEstado() {
		return estado;
	}
}
