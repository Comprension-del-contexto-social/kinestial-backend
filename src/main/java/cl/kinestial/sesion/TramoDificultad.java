package cl.kinestial.sesion;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/** Un segmento de 10° marcado en una repetición (arquitectura.md, 4.3, paso 6). */
@Embeddable
public class TramoDificultad {

	private int repeticion;
	private int desdeGrados;
	private int hastaGrados;
	@Enumerated(EnumType.STRING)
	private CuerpoSesion.Criterio criterio;
	private double tiempoMs;

	protected TramoDificultad() {
	}

	TramoDificultad(CuerpoSesion.Tramo t) {
		this.repeticion = t.repeticion();
		this.desdeGrados = t.desde();
		this.hastaGrados = t.hasta();
		this.criterio = t.criterio();
		this.tiempoMs = t.tiempoMs();
	}

	CuerpoSesion.Tramo comoTramo() {
		return new CuerpoSesion.Tramo(repeticion, desdeGrados, hastaGrados, criterio, tiempoMs);
	}
}
