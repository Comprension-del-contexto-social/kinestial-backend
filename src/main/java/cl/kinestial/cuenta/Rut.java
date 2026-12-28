package cl.kinestial.cuenta;

/** RUT como viaja en la API: sin puntos, con guion y K mayúscula. */
public final class Rut {

	private Rut() {
	}

	/** Comprueba el formato y el dígito verificador (módulo 11). No dice si el RUT existe. */
	public static boolean esValido(String rut) {
		if (rut == null || !rut.matches("[0-9]{7,8}-[0-9K]")) {
			return false;
		}
		int guion = rut.length() - 2;
		int suma = 0;
		for (int i = 0; i < guion; i++) {
			suma += (rut.charAt(guion - 1 - i) - '0') * (2 + i % 6);
		}
		int resto = 11 - suma % 11;
		char esperado = resto == 11 ? '0' : resto == 10 ? 'K' : (char) ('0' + resto);
		return rut.charAt(rut.length() - 1) == esperado;
	}
}
