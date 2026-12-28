package cl.kinestial.paciente;

import cl.kinestial.comun.Rechazo;
import cl.kinestial.comun.Texto;
import cl.kinestial.cuenta.Rut;
import cl.kinestial.cuenta.VinculoProfesional;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Sin un registro vigente se rechaza toda sesión (RF-01). */
@Entity
@Table(schema = "identidad")
public class Consentimiento {

	public enum Modalidad { ESCRITO, DIGITAL }

	public enum Titular { PACIENTE, TERCERO }

	public record Tercero(String nombre, String rut, String relacion) {
	}

	public record Datos(LocalDate fecha, Modalidad modalidad, Titular titular, Tercero tercero) {
	}

	@Id
	private UUID id;
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private Paciente paciente;
	private LocalDate fecha;
	@Enumerated(EnumType.STRING)
	private Modalidad modalidad;
	@Enumerated(EnumType.STRING)
	private Titular titular;
	private String terceroNombre;
	private String terceroRut;
	private String terceroRelacion;
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private VinculoProfesional registradoPorVinculo;
	private Instant registradoEn;
	private Instant revocadoEn;

	protected Consentimiento() {
	}

	public Consentimiento(Paciente paciente, Datos datos, VinculoProfesional autor, LocalDate hoy, Instant ahora) {
		if (datos.fecha() == null || datos.modalidad() == null || datos.titular() == null) {
			throw Rechazo.invalido("Completa la fecha, la modalidad y el titular.");
		}
		if (datos.fecha().isAfter(hoy) || datos.fecha().getYear() < 2000) {
			throw Rechazo.invalido("La fecha del consentimiento no puede ser futura.");
		}
		if ((datos.titular() == Titular.TERCERO) != (datos.tercero() != null)) {
			throw Rechazo.invalido("Los datos del tercero van solo cuando es quien consiente.");
		}
		this.id = UUID.randomUUID();
		this.paciente = paciente;
		this.fecha = datos.fecha();
		this.modalidad = datos.modalidad();
		this.titular = datos.titular();
		if (datos.tercero() != null) {
			if (!Rut.esValido(datos.tercero().rut())) {
				throw Rechazo.invalido("El RUT del tercero no es válido.");
			}
			this.terceroNombre = Texto.obligatorio(datos.tercero().nombre(), 120, "El nombre del tercero");
			this.terceroRut = datos.tercero().rut();
			this.terceroRelacion = Texto.obligatorio(datos.tercero().relacion(), 60, "La relación del tercero");
		}
		this.registradoPorVinculo = autor;
		this.registradoEn = ahora;
	}

	public void revocar(Instant ahora) {
		this.revocadoEn = ahora;
	}
}
