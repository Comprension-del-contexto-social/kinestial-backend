package cl.kinestial.paciente;

/** En grados. */
public record Rango(Double minimo, Double maximo) {

	public boolean esValido() {
		return minimo != null && maximo != null && minimo >= 0 && minimo < maximo && maximo <= 180;
	}
}
