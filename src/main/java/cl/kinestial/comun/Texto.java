package cl.kinestial.comun;

public final class Texto {

	private Texto() {
	}

	/** Recorta los bordes y rechaza lo que supera el largo. PostgreSQL no admite el carácter nulo. */
	public static String limpio(String texto, int maximo, String campo) {
		String limpio = texto == null ? "" : texto.strip();
		if (limpio.length() > maximo) {
			throw Rechazo.invalido(campo + " supera los " + maximo + " caracteres.");
		}
		if (limpio.indexOf('\0') >= 0) {
			throw Rechazo.invalido(campo + " tiene caracteres no admitidos.");
		}
		return limpio;
	}

	public static String obligatorio(String texto, int maximo, String campo) {
		String limpio = limpio(texto, maximo, campo);
		if (limpio.isEmpty()) {
			throw Rechazo.invalido(campo + " es obligatorio.");
		}
		return limpio;
	}
}
