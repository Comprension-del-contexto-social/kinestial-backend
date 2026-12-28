package cl.kinestial;

import static org.assertj.core.api.Assertions.assertThat;

import cl.kinestial.Cliente.Respuesta;
import cl.kinestial.cuenta.Cuenta;
import cl.kinestial.cuenta.Institucion;
import cl.kinestial.cuenta.Rut;
import cl.kinestial.cuenta.VinculoProfesional;
import cl.kinestial.ejemplo.DatosDeEjemplo;
import jakarta.persistence.EntityManager;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpRequest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** Recorre la API por HTTP, con el servidor y PostgreSQL reales. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles("ejemplo")
@Import(PostgresEmbebido.class)
@ExtendWith(OutputCaptureExtension.class)
class ApiTest {

	private static final String CAMILA = "11111111-1";
	private static final String DANIELA = "22222222-2";
	private static final String ANA = "33333333-3";
	private static final AtomicInteger NUMERO = new AtomicInteger(15_000_000);

	@LocalServerPort
	private int puerto;
	@Autowired
	private JdbcClient jdbc;
	@Autowired
	private EntityManager em;
	@Autowired
	private TransactionTemplate transaccion;
	@Autowired
	private PasswordEncoder codificador;

	private Cliente camila;

	@BeforeEach
	void ingresar() {
		camila = new Cliente(puerto).ingresar(CAMILA);
	}

	// ---- apoyo

	private static String rutNuevo() {
		int numero = NUMERO.incrementAndGet();
		return "0123456789K".chars().mapToObj(dv -> numero + "-" + (char) dv).filter(Rut::esValido).findFirst().orElseThrow();
	}

	private Respuesta crear(Cliente quien, String rut) {
		return quien.post("/pacientes", """
			{"rut":"%s","nombre":"Paciente de prueba","contextoClinico":"","articulacion":"RODILLA","movimiento":"FLEXION","lado":"DERECHO"}"""
			.formatted(rut));
	}

	private String pacienteNuevo(Cliente quien, boolean conConsentimiento) {
		String id = crear(quien, rutNuevo()).cuerpo().get("id").asString();
		if (conConsentimiento) {
			assertThat(quien.post("/pacientes/" + id + "/consentimiento", CONSENTIMIENTO).estado()).isEqualTo(201);
		}
		return id;
	}

	private static final String CONSENTIMIENTO = """
		{"fecha":"2026-01-05","modalidad":"ESCRITO","titular":"PACIENTE"}""";

	private String especialistaNuevo(String institucionExistente) {
		String rut = rutNuevo();
		transaccion.executeWithoutResult(t -> {
			Institucion institucion = institucionExistente == null ? new Institucion("Otra institución")
				: em.createQuery("select i from Institucion i where i.nombre = :n", Institucion.class)
					.setParameter("n", institucionExistente).getSingleResult();
			if (institucionExistente == null) {
				em.persist(institucion);
			}
			Cuenta cuenta = new Cuenta(rut, "Especialista de prueba", Instant.now());
			cuenta.activar(codificador.encode(DatosDeEjemplo.CONTRASENA));
			em.persist(cuenta);
			em.persist(new VinculoProfesional(cuenta, institucion, "Kinesiología", Instant.now()));
		});
		return rut;
	}

	private String idDe(Cliente quien, String nombre) {
		for (JsonNode p : quien.get("/pacientes").cuerpo()) {
			if (p.get("nombre").asString().equals(nombre)) {
				return p.get("id").asString();
			}
		}
		throw new AssertionError("No está " + nombre);
	}

	/** Una captura real de ejemplo, de rodilla. */
	private ObjectNode captura() {
		String ana = idDe(camila, "Ana Torres");
		String sesion = camila.get("/pacientes/" + ana + "/evolucion").cuerpo().get("sesiones").get(0).get("id").asString();
		return (ObjectNode) camila.get("/pacientes/" + ana + "/sesiones/" + sesion + "/captura").cuerpo();
	}

	private static String ruta(String paciente, Object sesion) {
		return "/pacientes/" + paciente + "/sesiones/" + sesion;
	}

	private static <T> List<T> aLaVez(int veces, Callable<T> tarea) throws Exception {
		try (var hilos = Executors.newFixedThreadPool(veces)) {
			List<T> resultados = new ArrayList<>();
			for (var futuro : hilos.invokeAll(IntStream.range(0, veces).mapToObj(i -> tarea).toList())) {
				resultados.add(futuro.get());
			}
			return resultados;
		}
	}

	// ---- acceso

	@Test
	void sinSesionResponde401YDejaElTokenCsrf() {
		var nadie = new Cliente(puerto);
		Respuesta r = nadie.get("/autenticacion/yo");
		assertThat(r.estado()).isEqualTo(401);
		assertThat(r.codigo()).isEqualTo("SIN_SESION");
		assertThat(nadie.cookie("XSRF-TOKEN")).isNotBlank();
		assertThat(nadie.get("/pacientes").estado()).isEqualTo(401);
	}

	@Test
	void datosDelUsuarioSegunSuRol() {
		assertThat(camila.get("/autenticacion/yo").cuerpo().toString()).isEqualTo(
			"{\"nombre\":\"Camila Rojas\",\"rol\":\"ESPECIALISTA\",\"especialidad\":\"Kinesiología\",\"institucion\":\"Centro de Salud Providencia\"}");
		assertThat(new Cliente(puerto).ingresar(ANA).get("/autenticacion/yo").cuerpo().toString())
			.isEqualTo("{\"nombre\":\"Ana Torres\",\"rol\":\"PACIENTE\"}");
	}

	@Test
	void elErrorDeIngresoEsElMismoEnTodosLosCasos() {
		List<Respuesta> casos = new ArrayList<>();
		for (String[] c : new String[][] { { "33333333-3", "incorrecta" }, { "12345678-5", "kinestial" }, { "55555555-5", "kinestial" },
			{ "no es un rut", "x" }, { "' or 1=1 --", "x" }, { "\\u0000", "x" } }) {
			casos.add(new Cliente(puerto).post("/autenticacion/ingresar", "{\"rut\":\"%s\",\"contrasena\":\"%s\"}".formatted(c[0], c[1])));
		}
		assertThat(casos).allSatisfy(r -> {
			assertThat(r.estado()).isEqualTo(401);
			assertThat(r.cuerpo()).isEqualTo(casos.getFirst().cuerpo());
		});
		assertThat(new Cliente(puerto).post("/autenticacion/ingresar", "{}").estado()).isEqualTo(401);
	}

	@Test
	void cincoFallosFrenanAunConLaContrasenaCorrecta() {
		String rut = especialistaNuevo(null);
		var intruso = new Cliente(puerto);
		for (int i = 0; i < 5; i++) {
			intruso.post("/autenticacion/ingresar", "{\"rut\":\"%s\",\"contrasena\":\"no\"}".formatted(rut));
		}
		assertThat(intruso.post("/autenticacion/ingresar", "{\"rut\":\"%s\",\"contrasena\":\"kinestial\"}".formatted(rut)).estado()).isEqualTo(401);
	}

	@Test
	void alIngresarCambiaLaSesionYAlSalirDejaDeServir() {
		String anterior = camila.cookie("SESION");
		camila.ingresar(CAMILA);
		String vigente = camila.cookie("SESION");
		assertThat(vigente).isNotEqualTo(anterior);
		assertThat(conCookie("SESION=" + anterior)).isEqualTo(401);
		assertThat(conCookie("SESION=" + vigente)).isEqualTo(200);
		assertThat(camila.post("/autenticacion/salir", null).estado()).isEqualTo(204);
		assertThat(conCookie("SESION=" + vigente)).isEqualTo(401);
	}

	private int conCookie(String cookie) {
		return conCookie(cookie, "/api/pacientes");
	}

	private int conCookie(String cookie, String ruta) {
		return new Cliente(puerto).enviar(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + puerto + ruta))
			.header("Cookie", cookie).build()).estado();
	}

	@Test
	void cabecerasYCookies() {
		var r = new Cliente(puerto).post("/autenticacion/ingresar", "{\"rut\":\"%s\",\"contrasena\":\"kinestial\"}".formatted(CAMILA)).http();
		assertThat(r.headers().allValues("Set-Cookie")).anySatisfy(c -> assertThat(c).startsWith("SESION=").contains("HttpOnly", "SameSite=Lax"));
		assertThat(r.headers().firstValue("Cache-Control").orElse("")).contains("no-store");
		assertThat(r.headers().firstValue("X-Content-Type-Options")).contains("nosniff");
	}

	@Test
	void sinTokenCsrfNoSeModificaNada() {
		String id = pacienteNuevo(camila, false);
		for (String[] c : new String[][] { { "POST", "/pacientes" }, { "POST", "/pacientes/" + id + "/credencial" },
			{ "PUT", "/pacientes/" + id + "/configuracion" }, { "POST", "/autenticacion/salir" }, { "POST", "/autenticacion/ingresar" } }) {
			Respuesta r = camila.pedir(c[0], c[1], "{}", false);
			assertThat(r.estado()).as(c[1]).isEqualTo(403);
			assertThat(r.codigo()).isEqualTo("CSRF");
		}
	}

	@Test
	void cadaRolSoloEntraALoSuyo() {
		var ana = new Cliente(puerto).ingresar(ANA);
		String id = idDe(camila, "Ana Torres");
		assertThat(ana.get("/pacientes").estado()).isEqualTo(403);
		assertThat(ana.get("/pacientes/" + id).estado()).isEqualTo(403);
		assertThat(ana.post("/pacientes/" + id + "/conclusiones", "{\"observacion\":\"x\",\"publicar\":true}").estado()).isEqualTo(403);
		assertThat(camila.get("/mi-panel").estado()).isEqualTo(403);
	}

	// ---- aislamiento

	@Test
	void unaFichaAjenaNoExisteEnNingunaRuta() {
		String id = idDe(camila, "Ana Torres");
		String sesion = camila.get("/pacientes/" + id + "/evolucion").cuerpo().get("sesiones").get(0).get("id").asString();
		String conclusion = camila.get("/pacientes/" + id + "/conclusiones").cuerpo().get(0).get("id").asString();
		// De otra institución, y de la misma pero sin relación con el encargado.
		for (String rut : new String[] { especialistaNuevo(null), especialistaNuevo("Centro de Salud Providencia") }) {
			var ajeno = new Cliente(puerto).ingresar(rut);
			assertThat(ajeno.get("/pacientes").cuerpo().size()).isZero();
			String base = "/pacientes/" + id;
			List<Respuesta> respuestas = List.of(ajeno.get(base), ajeno.get(base + "/evolucion"), ajeno.get(base + "/conclusiones"),
				ajeno.get(base + "/configuracion"), ajeno.get(ruta(id, sesion)), ajeno.get(ruta(id, sesion) + "/captura"),
				ajeno.post(base + "/credencial", null), ajeno.post(base + "/consentimiento", CONSENTIMIENTO),
				ajeno.post(base + "/conclusiones", "{\"observacion\":\"x\",\"publicar\":true}"),
				ajeno.post(base + "/conclusiones/" + conclusion + "/publicar", null),
				ajeno.put(ruta(id, UUID.randomUUID()), captura().toString()));
			Respuesta inexistente = ajeno.get("/pacientes/" + UUID.randomUUID());
			assertThat(respuestas).allSatisfy(r -> {
				assertThat(r.estado()).isEqualTo(404);
				assertThat(r.cuerpo()).isEqualTo(inexistente.cuerpo());
			});
		}
	}

	@Test
	void unaSesionOConclusionDeOtroPacienteNoSeAlcanzaConUnaFichaPropia() {
		String ana = idDe(camila, "Ana Torres");
		String otra = pacienteNuevo(camila, true);
		String sesion = camila.get("/pacientes/" + ana + "/evolucion").cuerpo().get("sesiones").get(0).get("id").asString();
		assertThat(camila.get(ruta(otra, sesion)).estado()).isEqualTo(404);
		assertThat(camila.put(ruta(otra, sesion), captura().toString()).estado()).isEqualTo(409);
	}

	@Test
	void elPacienteSoloVeSusSesiones() {
		var ana = new Cliente(puerto).ingresar(ANA);
		String manuel = idDe(camila, "Manuel González");
		String ajena = camila.get("/pacientes/" + manuel + "/evolucion").cuerpo().get("sesiones").get(0).get("id").asString();
		assertThat(ana.get("/mi-panel/sesiones/" + ajena).estado()).isEqualTo(404);
		String propia = ana.get("/mi-panel/historial").cuerpo().get("sesiones").get(0).get("id").asString();
		assertThat(ana.get("/mi-panel/sesiones/" + propia).estado()).isEqualTo(200);
	}

	@Test
	void alRevocarElVinculoOLaAsignacionElAccesoSePierdeDeInmediato() {
		var daniela = new Cliente(puerto).ingresar(DANIELA);
		String ana = idDe(daniela, "Ana Torres");
		assertThat(daniela.get("/pacientes/" + ana).cuerpo().get("relacion").asString()).isEqualTo("ADYACENTE");
		jdbc.sql("update identidad.especialista_adyacente set revocado_en = now()").update();
		try {
			assertThat(daniela.get("/pacientes/" + ana).estado()).isEqualTo(404);
		} finally {
			jdbc.sql("update identidad.especialista_adyacente set revocado_en = null").update();
		}
		String rut = especialistaNuevo(null);
		var otro = new Cliente(puerto).ingresar(rut);
		jdbc.sql("update identidad.vinculo_profesional set activo = false where cuenta_id = (select id from identidad.cuenta where rut = ?)").param(rut).update();
		assertThat(otro.get("/pacientes").estado()).isEqualTo(403);
	}

	@Test
	void elEsquemaDeMovimientoNoIdentificaAlPaciente() {
		var columnas = jdbc.sql("select column_name from information_schema.columns where table_schema = 'movimiento'").query(String.class).list();
		assertThat(columnas).isNotEmpty().doesNotContain("nombre", "rut", "paciente_id", "cuenta_id");
		assertThat(jdbc.sql("select count(*) from movimiento.sesion s join identidad.paciente p on p.id = s.paciente_codigo").query(Integer.class).single()).isZero();
	}

	// ---- fichas

	@Test
	void crearActivarEIngresar(CapturedOutput salida) {
		String rut = rutNuevo();
		Respuesta creada = crear(camila, rut);
		assertThat(creada.estado()).isEqualTo(201);
		String primera = creada.cuerpo().get("credencial").asString();
		assertThat(primera).matches("[\\w-]{43}");
		String id = creada.cuerpo().get("id").asString();
		assertThat(camila.get("/pacientes/" + id).cuerpo().get("estadoCuenta").asString()).isEqualTo("PENDIENTE");
		assertThat(crear(camila, rut).estado()).isEqualTo(409);

		String segunda = camila.post("/pacientes/" + id + "/credencial", null).cuerpo().get("credencial").asString();
		assertThat(jdbc.sql("select count(*) from identidad.credencial_activacion where hash_credencial in (?, ?)").params(primera, segunda).query(Integer.class).single()).isZero();
		var paciente = new Cliente(puerto);
		assertThat(activar(paciente, rut, primera).estado()).isEqualTo(400);
		assertThat(activar(paciente, "12345678-5", segunda).cuerpo()).isEqualTo(activar(paciente, rut, "inventada").cuerpo());
		assertThat(activar(paciente, rut, segunda).estado()).isEqualTo(204);
		assertThat(activar(paciente, rut, segunda).estado()).isEqualTo(400);
		assertThat(paciente.ingresar(rut, "rodilla-azul").get("/mi-panel").cuerpo().get("conclusionEncargado").isNull()).isTrue();
		assertThat(camila.post("/pacientes/" + id + "/credencial", null).codigo()).isEqualTo("CUENTA_ACTIVA");
		assertThat(salida.getAll()).doesNotContain(rut, primera, segunda);
	}

	private Respuesta activar(Cliente c, String rut, String credencial) {
		return c.post("/autenticacion/activar", "{\"rut\":\"%s\",\"credencial\":\"%s\",\"contrasena\":\"rodilla-azul\"}".formatted(rut, credencial));
	}

	@Test
	void unaContrasenaObviaNoSeAceptaYLaCredencialSigueSirviendo() {
		String rut = rutNuevo();
		String credencial = crear(camila, rut).cuerpo().get("credencial").asString();
		var paciente = new Cliente(puerto);
		String datos = "{\"rut\":\"" + rut + "\",\"credencial\":\"" + credencial + "\",\"contrasena\":\"%s\"}";
		for (String obvia : new String[] { "12345678", "Kinestial2026", "contraseña1", "aaaaaaaaaa", "1212121212", rut,
			"mi" + rut.split("-")[0], "PASSWORD123", "corta1" }) {
			var rechazo = paciente.post("/autenticacion/activar", datos.formatted(obvia));
			assertThat(rechazo.codigo()).as(obvia).isEqualTo("DATOS_INVALIDOS");
			assertThat(rechazo.cuerpo().get("mensaje").asString()).startsWith("La contraseña debe contener al menos 8 caracteres");
		}
		// Con la misma credencial y en la misma página, después de todos esos rechazos.
		assertThat(paciente.post("/autenticacion/activar", datos.formatted("Kinestial123@1")).estado()).isEqualTo(204);
		assertThat(new Cliente(puerto).ingresar(rut, "Kinestial123@1").get("/mi-panel").estado()).isEqualTo(200);
	}

	@Test
	void lasConexionesAMediasNoDejanFueraALosDemas() throws Exception {
		var lentas = new ArrayList<Socket>();
		try {
			for (int i = 0; i < 300; i++) {
				var lenta = new Socket("127.0.0.1", puerto);
				lentas.add(lenta);
				lenta.getOutputStream().write(("POST /api/autenticacion/ingresar HTTP/1.1\r\nHost: localhost\r\n"
					+ "Content-Type: application/json\r\nContent-Length: 50\r\n\r\n{").getBytes());
			}
			Thread.sleep(500);
			var respuesta = CompletableFuture.supplyAsync(() -> camila.get("/pacientes").estado());
			assertThat(respuesta.get(5, TimeUnit.SECONDS)).isEqualTo(200);
		} finally {
			for (var lenta : lentas) {
				lenta.close();
			}
		}
	}

	@Test
	void restablecerElAccesoCambiaLaContrasenaYCierraLasSesiones(CapturedOutput salida) {
		String rut = rutNuevo();
		var creada = crear(camila, rut).cuerpo();
		String ruta = "/pacientes/" + creada.get("id").asString() + "/restablecimiento";
		assertThat(camila.post(ruta, null).codigo()).isEqualTo("CUENTA_PENDIENTE");
		activar(new Cliente(puerto), rut, creada.get("credencial").asString());
		var abierta = new Cliente(puerto).ingresar(rut, "rodilla-azul");

		// Solo la encargada: ni la adyacente, ni otro paciente, ni la propia persona.
		assertThat(new Cliente(puerto).ingresar(DANIELA).post(ruta, null).estado()).isEqualTo(403);
		assertThat(new Cliente(puerto).ingresar(ANA).post(ruta, null).estado()).isEqualTo(403);
		assertThat(abierta.post(ruta, null).estado()).isEqualTo(403);
		assertThat(new Cliente(puerto).ingresar(especialistaNuevo(null)).post(ruta, null).estado()).isEqualTo(404);

		String anulada = camila.post(ruta, null).cuerpo().get("credencial").asString();
		var emitida = camila.post(ruta, null);
		assertThat(emitida.estado()).isEqualTo(201);
		String credencial = emitida.cuerpo().get("credencial").asString();
		assertThat(Instant.parse(emitida.cuerpo().get("expiraEn").asString())).isBefore(Instant.now().plusSeconds(86_401));
		assertThat(abierta.get("/mi-panel").estado()).as("pedirlo no deja a nadie fuera").isEqualTo(200);
		assertThat(restablecer(rut, anulada)).isEqualTo(400);
		assertThat(restablecer("12345678-5", credencial)).isEqualTo(400);

		// Aunque la contraseña olvidada haya frenado los intentos.
		for (int i = 0; i < 6; i++) {
			new Cliente(puerto).post("/autenticacion/ingresar", "{\"rut\":\"%s\",\"contrasena\":\"olvidada\"}".formatted(rut));
		}
		assertThat(restablecer(rut, credencial)).isEqualTo(204);
		assertThat(restablecer(rut, credencial)).as("un solo uso").isEqualTo(400);
		assertThat(abierta.get("/mi-panel").estado()).as("la sesión anterior se cierra").isEqualTo(401);
		assertThat(new Cliente(puerto).post("/autenticacion/ingresar", "{\"rut\":\"%s\",\"contrasena\":\"rodilla-azul\"}".formatted(rut)).estado()).isEqualTo(401);
		assertThat(new Cliente(puerto).ingresar(rut, "codo-verde-9").get("/mi-panel").estado()).isEqualTo(200);
		assertThat(jdbc.sql("select count(*) from identidad.registro_acceso where accion = 'RESTABLECER_ACCESO' and paciente_id = ?::uuid")
			.param(creada.get("id").asString()).query(Integer.class).single()).isEqualTo(2);
		assertThat(salida.getAll()).doesNotContain(rut, credencial);
	}

	private int restablecer(String rut, String credencial) {
		return new Cliente(puerto).post("/autenticacion/activar",
			"{\"rut\":\"%s\",\"credencial\":\"%s\",\"contrasena\":\"codo-verde-9\"}".formatted(rut, credencial)).estado();
	}

	@Test
	void unRestablecimientoVenceAlDiaYSoloValeElUltimo() throws Exception {
		String rut = rutNuevo();
		var creada = crear(camila, rut).cuerpo();
		String ruta = "/pacientes/" + creada.get("id").asString() + "/restablecimiento";
		activar(new Cliente(puerto), rut, creada.get("credencial").asString());
		assertThat(aLaVez(6, () -> new Cliente(puerto).ingresar(CAMILA).post(ruta, null).estado())).containsOnly(201);
		assertThat(jdbc.sql("select count(*) from identidad.credencial_activacion where usada_en is null and cuenta_id = (select id from identidad.cuenta where rut = ?)")
			.param(rut).query(Integer.class).single()).isEqualTo(1);
		String credencial = camila.post(ruta, null).cuerpo().get("credencial").asString();
		jdbc.sql("update identidad.credencial_activacion set expira_en = now() where usada_en is null and cuenta_id = (select id from identidad.cuenta where rut = ?)").param(rut).update();
		assertThat(restablecer(rut, credencial)).isEqualTo(400);
	}

	@Test
	void laCuentaDeUnEspecialistaNoSeRestableceDesdeUnaFicha() {
		String rut = rutNuevo();
		var creada = crear(camila, rut).cuerpo();
		activar(new Cliente(puerto), rut, creada.get("credencial").asString());
		jdbc.sql("""
			insert into identidad.vinculo_profesional select gen_random_uuid(), c.id, v.institucion_id, 'Medicina', true, now()
			from identidad.cuenta c, identidad.vinculo_profesional v join identidad.cuenta d on d.id = v.cuenta_id
			where c.rut = ? and d.rut = ?""").params(rut, CAMILA).update();
		assertThat(camila.post("/pacientes/" + creada.get("id").asString() + "/restablecimiento", null).codigo()).isEqualTo("NO_DISPONIBLE");
	}

	@Test
	void unaCredencialVencidaNoSirve() {
		String rut = rutNuevo();
		String credencial = crear(camila, rut).cuerpo().get("credencial").asString();
		jdbc.sql("update identidad.credencial_activacion set expira_en = now() where cuenta_id = (select id from identidad.cuenta where rut = ?)").param(rut).update();
		assertThat(activar(new Cliente(puerto), rut, credencial).estado()).isEqualTo(400);
	}

	@Test
	void unaCredencialSeUsaUnaSolaVezAunqueLlegueRepetida() throws Exception {
		String rut = rutNuevo();
		String credencial = crear(camila, rut).cuerpo().get("credencial").asString();
		assertThat(aLaVez(6, () -> activar(new Cliente(puerto), rut, credencial).estado())).containsOnlyOnce(204).containsOnly(204, 400);
	}

	@Test
	void dosFichasConElMismoRutALaVezDejanUnaYNoRegistranElRut(CapturedOutput salida) throws Exception {
		String rut = rutNuevo();
		var estados = aLaVez(6, () -> crear(new Cliente(puerto).ingresar(CAMILA), rut).estado());
		assertThat(estados).containsOnlyOnce(201).containsOnly(201, 409);
		assertThat(salida.getAll()).doesNotContain(rut);
	}

	@ParameterizedTest
	@ValueSource(strings = {
		"{\"rut\":\"12345678-9\",\"nombre\":\"x\",\"articulacion\":\"CODO\",\"movimiento\":\"FLEXION\",\"lado\":\"DERECHO\"}",
		"{\"rut\":\"12345678-5\",\"nombre\":\" \",\"articulacion\":\"CODO\",\"movimiento\":\"FLEXION\",\"lado\":\"DERECHO\"}",
		"{\"rut\":\"12345678-5\",\"nombre\":\"x\\u0000\",\"articulacion\":\"CODO\",\"movimiento\":\"FLEXION\",\"lado\":\"DERECHO\"}",
		"{\"rut\":\"12345678-5\",\"nombre\":\"x\",\"articulacion\":\"CODO\",\"movimiento\":\"ABDUCCION\",\"lado\":\"DERECHO\"}",
		"{\"rut\":\"12345678-5\",\"nombre\":\"x\",\"articulacion\":\"CODO\",\"movimiento\":\"FLEXION\",\"lado\":\"DERECHO\",\"foto\":\"data:image/png\"}",
		"{\"rut\":\"12345678-5\",\"nombre\":\"x\",\"articulacion\":0,\"movimiento\":\"FLEXION\",\"lado\":\"DERECHO\"}",
		"{", "[]", "null", "\"x\"" })
	void unaFichaInvalidaSeRechaza(String cuerpo) {
		Respuesta r = camila.post("/pacientes", cuerpo);
		assertThat(r.estado()).isEqualTo(400);
		assertThat(r.codigo()).isEqualTo("DATOS_INVALIDOS");
		assertThat(r.cuerpo().size()).as("sin detalles internos").isEqualTo(2);
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = {
		"{\"fecha\":\"2099-01-01\",\"modalidad\":\"ESCRITO\",\"titular\":\"PACIENTE\"} | 400",
		"{\"fecha\":\"2026-01-05\",\"modalidad\":\"ESCRITO\",\"titular\":\"TERCERO\"} | 400",
		"{\"fecha\":\"2026-01-05\",\"modalidad\":\"ESCRITO\",\"titular\":\"PACIENTE\",\"tercero\":{\"nombre\":\"x\",\"rut\":\"12345678-5\",\"relacion\":\"x\"}} | 400",
		"{\"fecha\":\"2026-01-05\",\"modalidad\":\"DIGITAL\",\"titular\":\"TERCERO\",\"tercero\":{\"nombre\":\"x\",\"rut\":\"12345678-9\",\"relacion\":\"x\"}} | 400",
		"{\"fecha\":\"2026-01-05\",\"modalidad\":\"DIGITAL\",\"titular\":\"TERCERO\",\"tercero\":{\"nombre\":\"x\",\"rut\":\"12345678-5\",\"relacion\":\"Hija\"}} | 201" })
	void consentimiento(String cuerpo, int estado) {
		String id = pacienteNuevo(camila, false);
		assertThat(camila.post("/pacientes/" + id + "/consentimiento", cuerpo).estado()).isEqualTo(estado);
		assertThat(camila.get("/pacientes/" + id).cuerpo().get("consentimientoVigente").asBoolean()).isEqualTo(estado == 201);
		if (estado == 201) {
			assertThat(camila.post("/pacientes/" + id + "/consentimiento", cuerpo).estado()).isEqualTo(409);
		}
	}

	// ---- configuración

	private static String configuracion(String minimo, String maximo, int sinCambio) {
		return """
			{"rangoObjetivo":{"minimo":%s,"maximo":%s},"sesionesSinCambio":%d,"sesionesConDisminucion":2,"sesionesIndicadas":8,
			"periodoAdherenciaDias":30,"adherenciaVisible":true,"factorPermanencia":2,"factorVelocidad":0.4,"duracionMinimaTramoMs":300}"""
			.formatted(minimo, maximo, sinCambio);
	}

	@Test
	void cadaCambioDeConfiguracionCreaUnaVersionConAutor() {
		String id = pacienteNuevo(camila, false);
		String r = "/pacientes/" + id + "/configuracion";
		assertThat(camila.put(r, configuracion("0", "120", 3)).estado()).isEqualTo(200);
		assertThat(camila.put(r, configuracion("0", "120", 3)).estado()).isEqualTo(200);
		assertThat(new Cliente(puerto).ingresar(DANIELA).put(r, configuracion("0", "120", 4)).estado()).isEqualTo(200);
		JsonNode historial = camila.get(r).cuerpo().get("historial");
		assertThat(historial.size()).as("guardar lo mismo no crea una versión").isEqualTo(3);
		assertThat(historial.get(0).get("autor").asString()).isEqualTo("Daniela Muñoz");
		assertThat(historial.get(0).get("cambios").toString()).isEqualTo("[{\"parametro\":\"sesionesSinCambio\",\"anterior\":3,\"nuevo\":4}]");
	}

	@ParameterizedTest
	@CsvSource({ "-1,120", "0,181", "90,90", "100,20", "null,120", "1e999,120", "'\"0\"',120" })
	void unRangoInvalidoSeRechaza(String minimo, String maximo) {
		String id = pacienteNuevo(camila, false);
		assertThat(camila.put("/pacientes/" + id + "/configuracion", configuracion(minimo, maximo, 3)).estado()).isEqualTo(400);
	}

	// ---- sesiones

	@Test
	void sinConsentimientoNoSeGuardaUnaSesion() {
		String id = pacienteNuevo(camila, false);
		Respuesta r = camila.put(ruta(id, UUID.randomUUID()), captura().toString());
		assertThat(r.estado()).isEqualTo(403);
		assertThat(r.codigo()).isEqualTo("CONSENTIMIENTO_REQUERIDO");
	}

	@Test
	void laCapturaSeRecuperaIgualYReenviarNoDuplica() {
		String id = pacienteNuevo(camila, true);
		UUID sesion = UUID.randomUUID();
		ObjectNode enviada = captura();
		Respuesta primera = camila.put(ruta(id, sesion), enviada.toString());
		assertThat(primera.estado()).isEqualTo(201);
		assertThat(camila.get(ruta(id, sesion) + "/captura").cuerpo()).isEqualTo(enviada);

		ObjectNode alterada = enviada.deepCopy();
		((ObjectNode) alterada.get("metricas")).put("anguloMaximo", 10);
		Respuesta repetida = camila.put(ruta(id, sesion), alterada.toString());
		assertThat(repetida.estado()).isEqualTo(200);
		assertThat(repetida.cuerpo()).as("no se modifica").isEqualTo(primera.cuerpo());
		assertThat(camila.get("/pacientes/" + id + "/evolucion").cuerpo().get("sesiones").size()).isEqualTo(1);
	}

	@Test
	void elMismoEnvioSimultaneoGuardaUnaSesion() throws Exception {
		String id = pacienteNuevo(camila, true);
		UUID sesion = UUID.randomUUID();
		String cuerpo = captura().toString();
		assertThat(aLaVez(5, () -> camila.put(ruta(id, sesion), cuerpo).estado())).containsOnlyOnce(201).containsOnly(200, 201);
	}

	@ParameterizedTest
	@CsvSource({ "10,10,true", "10,10.1,false", "9,0,false", "11,0,true" })
	void completaLaCalculaElBackend(int detectadas, double perdida, boolean completa) {
		String id = pacienteNuevo(camila, true);
		ObjectNode c = captura();
		((ObjectNode) c.get("metricas")).put("repeticionesDetectadas", detectadas).put("senalPerdida", perdida);
		assertThat(camila.put(ruta(id, UUID.randomUUID()), c.toString()).cuerpo().get("completa").asBoolean()).isEqualTo(completa);
	}

	@Test
	void unaSesionFueraDelFormatoSeRechazaSinGuardarNada() {
		String id = pacienteNuevo(camila, true);
		List<Consumer<ObjectNode>> cambios = List.of(
			c -> c.put("imagen", "data:image/png;base64,AAAA"),
			c -> ((ObjectNode) c.get("puntos").get(0)).put("imagen", "x"),
			c -> c.putArray("puntos"), c -> c.putNull("puntos"), c -> c.putArray("reconstruccion"), c -> c.remove("metricas"),
			c -> c.remove("tramos"), c -> c.remove("inicio"), c -> c.put("lado", "IZQUIERDO"), c -> c.put("versionAlgoritmo", "<script>"),
			c -> c.put("fin", "2020-01-01T00:00:00Z"), c -> c.put("inicio", 0), c -> c.put("repeticionesIndicadas", 0),
			c -> ((ObjectNode) c.get("puntos").get(1)).put("t", 1e9),
			c -> ((ObjectNode) c.get("puntos").get(0)).put("t", -1),
			c -> ((ObjectNode) c.get("puntos").get(0)).putNull("t"),
			c -> ((ObjectNode) c.get("puntos").get(0)).putNull("p"),
			c -> ((ObjectNode) c.get("puntos").get(0)).putArray("p").addArray().add(1),
			c -> ((ObjectNode) c.get("reconstruccion").get(0)).put("angulo", 181),
			c -> ((ObjectNode) c.get("reconstruccion").get(0)).putNull("angulo"),
			c -> ((ObjectNode) c.get("metricas")).put("anguloMaximo", 180.1),
			c -> ((ObjectNode) c.get("metricas")).put("anguloMaximo", "95"),
			c -> ((ObjectNode) c.get("metricas")).putNull("anguloMinimo"),
			c -> ((ObjectNode) c.get("metricas")).put("velocidadMediaSensor", 10),
			c -> ((ObjectNode) c.get("parametros")).put("incertidumbre", 0),
			c -> ((ObjectNode) c.get("parametros")).putNull("camara"),
			c -> c.putArray("inercial"),
			c -> c.putArray("inercial").addNull(),
			c -> c.putArray("tramos").addObject().put("repeticion", 1).put("desde", 45).put("hasta", 55).put("criterio", "AMBOS").put("tiempoMs", 1));
		ObjectNode buena = captura();
		for (int i = 0; i < cambios.size(); i++) {
			ObjectNode c = buena.deepCopy();
			cambios.get(i).accept(c);
			Respuesta r = camila.put(ruta(id, UUID.randomUUID()), c.toString());
			assertThat(r.estado()).as("caso " + i).isEqualTo(400);
			assertThat(r.codigo()).isEqualTo("DATOS_INVALIDOS");
		}
		String infinito = buena.toString().replaceFirst("\"t\":[0-9.]+", "\"t\":1e999");
		assertThat(camila.put(ruta(id, UUID.randomUUID()), infinito).estado()).isEqualTo(400);
		assertThat(camila.get("/pacientes/" + id + "/evolucion").cuerpo().get("sesiones").size()).isZero();
	}

	@Test
	void unCuerpoDemasiadoGrandeNoSeLee() {
		assertThat(camila.post("/pacientes", "{\"nombre\":\"" + "x".repeat(70_000) + "\"}").estado()).isEqualTo(413);
	}

	// ---- evolución, conclusiones y panel

	@Test
	void evolucionDeEjemplo() {
		JsonNode ana = camila.get("/pacientes/" + idDe(camila, "Ana Torres") + "/evolucion").cuerpo();
		assertThat(ana.get("sesiones").size()).isEqualTo(5);
		assertThat(ana.get("sesiones").get(0).get("variacion").isNull()).isTrue();
		assertThat(ana.get("sesiones").get(2).get("variacion").toString()).as("+2° no se informa").isEqualTo("{\"detectable\":false,\"incertidumbre\":5.0}");
		assertThat(ana.get("sesiones").get(4).get("variacion").get("diferencia").asDouble()).isEqualTo(7.0);
		assertThat(ana.get("adherencia").toString()).isEqualTo("{\"realizadas\":5,\"indicadas\":8,\"periodoDias\":30}");
		JsonNode manuel = camila.get("/pacientes/" + idDe(camila, "Manuel González") + "/evolucion").cuerpo();
		assertThat(manuel.get("avisos").get("estancamiento").get("activo").asBoolean()).isTrue();
		JsonNode maria = camila.get("/pacientes/" + idDe(camila, "María Soto") + "/evolucion").cuerpo();
		assertThat(maria.get("sesiones").get(1).get("completa").asBoolean()).isFalse();
		assertThat(maria.get("adherencia").get("realizadas").asInt()).as("la incompleta cuenta").isEqualTo(2);
	}

	@Test
	void unBorradorSoloLoVeSuAutorYPublicadoNoCambia() {
		var daniela = new Cliente(puerto).ingresar(DANIELA);
		String ana = idDe(camila, "Ana Torres");
		String base = "/pacientes/" + ana + "/conclusiones";
		String texto = "Borrador " + UUID.randomUUID();
		JsonNode borrador = daniela.post(base, "{\"observacion\":\"%s\",\"indicaciones\":\"\",\"adheridaA\":null,\"publicar\":false}".formatted(texto)).cuerpo();
		String id = borrador.get("id").asString();
		var paciente = new Cliente(puerto).ingresar(ANA);
		assertThat(daniela.get(base).cuerpo().toString()).contains(texto);
		assertThat(camila.get(base).cuerpo().toString()).doesNotContain(texto);
		assertThat(paciente.get("/mi-panel").cuerpo().toString() + paciente.get("/mi-panel/historial").cuerpo()).doesNotContain(texto);
		assertThat(camila.put(base + "/" + id, "{\"observacion\":\"x\"}").estado()).as("ajeno").isEqualTo(404);
		assertThat(camila.post(base + "/" + id + "/publicar", null).estado()).isEqualTo(404);

		assertThat(daniela.post(base + "/" + id + "/publicar", null).estado()).isEqualTo(200);
		assertThat(daniela.put(base + "/" + id, "{\"observacion\":\"x\"}").codigo()).isEqualTo("YA_PUBLICADA");
		assertThat(daniela.post(base + "/" + id + "/publicar", null).estado()).isEqualTo(409);
		JsonNode panel = paciente.get("/mi-panel").cuerpo();
		assertThat(panel.get("conclusionesAdyacentes").get(0).get("observacion").asString()).isEqualTo(texto);
		assertThat(panel.get("conclusionEncargado").get("autor").asString()).isEqualTo("Camila Rojas");
		assertThat(panel.get("conclusionEncargado").get("adheridas").size()).isEqualTo(1);
	}

	@Test
	void soloSeAdhiereAUnaConclusionPublicadaDelEncargadoDeEsaFicha() {
		var daniela = new Cliente(puerto).ingresar(DANIELA);
		String otra = pacienteNuevo(camila, false);
		String deAna = camila.get("/pacientes/" + idDe(camila, "Ana Torres") + "/conclusiones").cuerpo().valueStream()
			.filter(c -> c.get("autor").get("esEncargado").asBoolean()).findFirst().orElseThrow().get("id").asString();
		String cuerpo = "{\"observacion\":\"x\",\"indicaciones\":\"\",\"adheridaA\":\"%s\",\"publicar\":true}";
		assertThat(daniela.post("/pacientes/" + otra + "/conclusiones", cuerpo.formatted(deAna)).estado()).isEqualTo(400);
		assertThat(daniela.post("/pacientes/" + otra + "/conclusiones", "{\"observacion\":\" \",\"indicaciones\":\"\",\"publicar\":true}").estado()).isEqualTo(400);
		String propia = camila.post("/pacientes/" + otra + "/conclusiones", "{\"observacion\":\"<b>hola</b>\",\"indicaciones\":\"\",\"publicar\":true}").cuerpo().get("id").asString();
		assertThat(daniela.post("/pacientes/" + otra + "/conclusiones", cuerpo.formatted(propia)).estado()).isEqualTo(201);
	}

	@Test
	void laAdherenciaOcultaNoLlegaAlPaciente() {
		String id = idDe(camila, "María Soto");
		var maria = new Cliente(puerto).ingresar("44444444-4");
		assertThat(maria.get("/mi-panel").cuerpo().has("adherencia")).isTrue();
		camila.put("/pacientes/" + id + "/configuracion", configuracion("0", "135", 3).replace("true", "false"));
		assertThat(maria.get("/mi-panel").cuerpo().has("adherencia")).isFalse();
		JsonNode panel = maria.get("/mi-panel").cuerpo();
		assertThat(panel.get("evolucion").size()).as("solo completas").isEqualTo(1);
	}

	@Test
	void cadaAperturaQuedaEnElRegistroDeAccesos() {
		String id = pacienteNuevo(camila, true);
		UUID sesion = UUID.randomUUID();
		camila.put(ruta(id, sesion), captura().toString());
		camila.get("/pacientes/" + id);
		camila.get("/pacientes/" + id + "/evolucion");
		camila.get(ruta(id, sesion));
		camila.get(ruta(id, sesion) + "/captura");
		assertThat(jdbc.sql("select accion from identidad.registro_acceso where paciente_id = ?::uuid order by fecha_hora").param(id).query(String.class).list())
			.containsExactly("VER_FICHA", "VER_EVOLUCION", "VER_SESION", "VER_SESION");
	}

	@Test
	void loDesconocidoNoRevelaDetalles() {
		assertThat(camila.get("/pacientes/no-es-un-uuid").estado()).isEqualTo(404);
		assertThat(camila.get("/no-existe").codigo()).isEqualTo("NO_ENCONTRADO");
		assertThat(conCookie("SESION=" + camila.cookie("SESION"), "/error")).isEqualTo(403);
		Respuesta r = camila.put("/pacientes", "{}");
		assertThat(r.estado()).isEqualTo(405);
		assertThat(r.http().body()).doesNotContain("exception", "trace", "spring");
	}
}
