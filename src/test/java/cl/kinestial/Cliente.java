package cl.kinestial;

import java.io.IOException;
import java.net.CookieManager;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Un navegador mínimo: guarda cookies y devuelve el token CSRF, como la web. */
class Cliente {

	record Respuesta(int estado, JsonNode cuerpo, HttpResponse<String> http) {

		String codigo() {
			return cuerpo.path("codigo").asString("");
		}
	}

	static final JsonMapper JSON = JsonMapper.builder().build();

	final CookieManager cookies = new CookieManager();
	private final HttpClient http = HttpClient.newBuilder().cookieHandler(cookies).build();
	private final String base;

	Cliente(int puerto) {
		this.base = "http://127.0.0.1:" + puerto + "/api";
	}

	Cliente ingresar(String rut) {
		return ingresar(rut, "kinestial");
	}

	Cliente ingresar(String rut, String contrasena) {
		Respuesta r = post("/autenticacion/ingresar", """
			{"rut":"%s","contrasena":"%s"}""".formatted(rut, contrasena));
		if (r.estado != 200) {
			throw new AssertionError("No ingresó " + rut + ": " + r.estado + " " + r.cuerpo);
		}
		return this;
	}

	Respuesta get(String ruta) {
		return pedir("GET", ruta, null, true);
	}

	Respuesta post(String ruta, String cuerpo) {
		return pedir("POST", ruta, cuerpo, true);
	}

	Respuesta put(String ruta, String cuerpo) {
		return pedir("PUT", ruta, cuerpo, true);
	}

	Respuesta pedir(String metodo, String ruta, String cuerpo, boolean conCsrf) {
		var peticion = HttpRequest.newBuilder(URI.create(base + ruta))
			.method(metodo, cuerpo == null ? BodyPublishers.noBody() : BodyPublishers.ofString(cuerpo));
		if (cuerpo != null) {
			peticion.header("Content-Type", "application/json");
		}
		if (conCsrf && !metodo.equals("GET")) {
			if (cookie("XSRF-TOKEN") == null) {
				get("/autenticacion/yo");
			}
			peticion.header("X-XSRF-TOKEN", cookie("XSRF-TOKEN"));
		}
		return enviar(peticion.build());
	}

	Respuesta enviar(HttpRequest peticion) {
		try {
			var r = http.send(peticion, BodyHandlers.ofString());
			return new Respuesta(r.statusCode(), r.body().isEmpty() ? JSON.nullNode() : JSON.readTree(r.body()), r);
		} catch (IOException e) {
			throw new AssertionError(e);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new AssertionError(e);
		}
	}

	String cookie(String nombre) {
		return cookies.getCookieStore().getCookies().stream().filter(c -> c.getName().equals(nombre) && !c.getValue().isEmpty())
			.map(HttpCookie::getValue).findFirst().orElse(null);
	}
}
