package cl.kinestial.cuenta;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/** De un solo uso. Activa una cuenta (siete días, RF-01) o restablece su contraseña (un día). Solo se guarda su hash. */
@Entity
@Table(schema = "identidad")
public class CredencialActivacion {

	static final Duration PARA_ACTIVAR = Duration.ofDays(7);
	static final Duration PARA_RESTABLECER = Duration.ofDays(1);

	@Id
	private UUID id;
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private Cuenta cuenta;
	private String hashCredencial;
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private VinculoProfesional emitidaPorVinculo;
	private boolean restablece;
	private Instant creadaEn;
	private Instant expiraEn;
	private Instant usadaEn;

	protected CredencialActivacion() {
	}

	CredencialActivacion(Cuenta cuenta, String hashCredencial, VinculoProfesional emisor, Instant ahora) {
		this.id = UUID.randomUUID();
		this.cuenta = cuenta;
		this.hashCredencial = hashCredencial;
		this.emitidaPorVinculo = emisor;
		this.creadaEn = ahora;
		this.restablece = cuenta.getEstado() != Cuenta.Estado.PENDIENTE;
		this.expiraEn = ahora.plus(restablece ? PARA_RESTABLECER : PARA_ACTIVAR);
	}

	boolean sirve(String rut, Instant ahora) {
		return usadaEn == null && ahora.isBefore(expiraEn) && cuenta.getRut().equals(rut)
			&& restablece == (cuenta.getEstado() != Cuenta.Estado.PENDIENTE);
	}

	void usar(String hashContrasena, Instant ahora) {
		usadaEn = ahora;
		cuenta.activar(hashContrasena);
	}

	Instant getExpiraEn() {
		return expiraEn;
	}
}
