package cl.kinestial.conclusion;

import cl.kinestial.cuenta.VinculoProfesional;
import cl.kinestial.paciente.Paciente;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Texto escrito por el especialista: el sistema no genera ni sugiere contenido (RNF-06). Publicada, no se modifica. */
@Entity
@Table(schema = "identidad")
public class ConclusionClinica {

	public enum Estado { BORRADOR, PUBLICADA }

	@Id
	private UUID id;
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private Paciente paciente;
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private VinculoProfesional autorVinculo;
	@Column(name = "adherida_a_id")
	private UUID adheridaAId;
	private String observacion;
	private String indicaciones;
	@Enumerated(EnumType.STRING)
	private Estado estado;
	private Instant creadaEn;
	private Instant publicadaEn;

	protected ConclusionClinica() {
	}

	public ConclusionClinica(Paciente paciente, VinculoProfesional autor, Instant ahora) {
		this.id = UUID.randomUUID();
		this.paciente = paciente;
		this.autorVinculo = autor;
		this.estado = Estado.BORRADOR;
		this.creadaEn = ahora;
	}

	public ConclusionClinica escribir(String observacion, String indicaciones, UUID adheridaAId) {
		this.observacion = observacion;
		this.indicaciones = indicaciones;
		this.adheridaAId = adheridaAId;
		return this;
	}

	public ConclusionClinica publicar(Instant ahora) {
		this.estado = Estado.PUBLICADA;
		this.publicadaEn = ahora;
		return this;
	}

	public boolean esDelEncargado() {
		return paciente.esEncargado(autorVinculo);
	}

	public boolean estaPublicada() {
		return estado == Estado.PUBLICADA;
	}

	/** La de publicación o, en un borrador, la de creación. */
	public Instant getFecha() {
		return publicadaEn != null ? publicadaEn : creadaEn;
	}

	public UUID getId() {
		return id;
	}

	public VinculoProfesional getAutorVinculo() {
		return autorVinculo;
	}

	public UUID getAdheridaAId() {
		return adheridaAId;
	}

	public String getObservacion() {
		return observacion;
	}

	public String getIndicaciones() {
		return indicaciones;
	}

	public Estado getEstado() {
		return estado;
	}
}
