package cl.kinestial.paciente;

import cl.kinestial.comun.Rechazo;

/** El movimiento que sigue una ficha. Cada paciente tiene uno (ADR 0001, T17). */
public record MovimientoSeguido(Articulacion articulacion, Movimiento movimiento, Lado lado) {

	public enum Articulacion { RODILLA, CODO, HOMBRO }

	public enum Movimiento { FLEXION, ABDUCCION }

	public enum Lado { IZQUIERDO, DERECHO }

	/** Los cuatro movimientos del prototipo (arquitectura.md, 4.1). */
	public MovimientoSeguido {
		boolean admitido = articulacion != null && lado != null
			&& (movimiento == Movimiento.FLEXION || movimiento == Movimiento.ABDUCCION && articulacion == Articulacion.HOMBRO);
		if (!admitido) {
			throw Rechazo.invalido("La articulación y el movimiento no corresponden a una medición disponible.");
		}
	}
}
