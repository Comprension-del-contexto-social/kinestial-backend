package cl.kinestial.ejemplo;

import cl.kinestial.conclusion.ConclusionClinica;
import cl.kinestial.cuenta.Cuenta;
import cl.kinestial.cuenta.EspecialistaAdyacente;
import cl.kinestial.cuenta.Institucion;
import cl.kinestial.cuenta.VinculoProfesional;
import cl.kinestial.paciente.ConfiguracionClinica;
import cl.kinestial.paciente.Consentimiento;
import cl.kinestial.paciente.MovimientoSeguido;
import cl.kinestial.paciente.MovimientoSeguido.Articulacion;
import cl.kinestial.paciente.MovimientoSeguido.Lado;
import cl.kinestial.paciente.MovimientoSeguido.Movimiento;
import cl.kinestial.paciente.Paciente;
import cl.kinestial.paciente.Rango;
import cl.kinestial.sesion.CuerpoSesion;
import cl.kinestial.sesion.SesionService;
import jakarta.persistence.EntityManager;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.zip.GZIPInputStream;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Personas ficticias para desarrollo y demostraciones, con fechas relativas a hoy. Solo con el perfil
 * `ejemplo`: la contraseña es conocida y no debe existir en un despliegue real.
 */
@Component
@Profile("ejemplo")
public class DatosDeEjemplo implements ApplicationRunner {

	public static final String CONTRASENA = "kinestial";
	private static final ZoneId CHILE = ZoneId.of("America/Santiago");

	record SesionDeEjemplo(String rut, int dias, CuerpoSesion cuerpo) {
	}

	private final EntityManager em;
	private final PasswordEncoder codificador;
	private final SesionService sesiones;
	private final JsonMapper json;

	DatosDeEjemplo(EntityManager em, PasswordEncoder codificador, SesionService sesiones, JsonMapper json) {
		this.em = em;
		this.codificador = codificador;
		this.sesiones = sesiones;
		this.json = json;
	}

	@Override
	@Transactional
	public void run(ApplicationArguments argumentos) throws IOException {
		if (em.createQuery("select count(i) from Institucion i", Long.class).getSingleResult() > 0) {
			return;
		}
		Institucion centro = guardar(new Institucion("Centro de Salud Providencia"));
		VinculoProfesional camila = especialista("11111111-1", "Camila Rojas", "Kinesiología", centro);
		VinculoProfesional daniela = especialista("22222222-2", "Daniela Muñoz", "Enfermería", centro);
		guardar(new EspecialistaAdyacente(camila, daniela, haceDias(60, 9)));

		Paciente ana = paciente("33333333-3", "Ana Torres", true, camila, "Postoperatorio de ligamento cruzado anterior.",
			new MovimientoSeguido(Articulacion.RODILLA, Movimiento.FLEXION, Lado.DERECHO), new Rango(0.0, 120.0));
		Paciente maria = paciente("44444444-4", "María Soto", true, camila, "Fractura de radio, sin inmovilización desde hace dos semanas.",
			new MovimientoSeguido(Articulacion.CODO, Movimiento.FLEXION, Lado.IZQUIERDO), new Rango(0.0, 135.0));
		Paciente manuel = paciente("55555555-5", "Manuel González", false, camila, "Lesión del manguito rotador, tratamiento sin cirugía.",
			new MovimientoSeguido(Articulacion.HOMBRO, Movimiento.FLEXION, Lado.DERECHO), new Rango(0.0, 160.0));
		// Sin consentimiento: no se puede medir (RF-01).
		paciente("66666666-6", "José Rojas", false, camila, "Luxación de hombro.",
			new MovimientoSeguido(Articulacion.HOMBRO, Movimiento.ABDUCCION, Lado.IZQUIERDO), null);

		for (SesionDeEjemplo s : leerSesiones()) {
			Paciente paciente = List.of(ana, maria, manuel).stream()
				.filter(p -> p.getCuenta().getRut().equals(s.rut())).findFirst().orElseThrow();
			sesiones.persistir(UUID.randomUUID(), paciente, camila, enFecha(s.cuerpo(), haceDias(s.dias(), 10)));
		}

		guardar(new ConclusionClinica(ana, camila, haceDias(23, 12)).escribir(
			"Hoy hicimos la primera medición de tu rodilla. Nos va a servir como punto de partida para comparar.",
			"Camina en terreno plano durante 15 minutos al día.", null).publicar(haceDias(23, 12)));
		ConclusionClinica ultima = guardar(new ConclusionClinica(ana, camila, haceDias(2, 12)).escribir(
			"Doblas la rodilla más que en la sesión pasada. Entre los 60 y los 70 grados todavía te detienes un momento, y en esa parte del movimiento vamos a trabajar.",
			"Dos series de diez flexiones lentas, mañana y tarde. Si aparece dolor, detente y descansa.", null).publicar(haceDias(2, 12)));
		guardar(new ConclusionClinica(ana, daniela, haceDias(2, 13)).escribir(
			"Revisé la zona de la cirugía durante la sesión. Mantén el vendaje como lo conversamos.", "", ultima.getId())
			.publicar(haceDias(2, 13)));
	}

	private VinculoProfesional especialista(String rut, String nombre, String especialidad, Institucion institucion) {
		return guardar(new VinculoProfesional(cuenta(rut, nombre, true), institucion, especialidad, haceDias(90, 9)));
	}

	private Paciente paciente(String rut, String nombre, boolean activa, VinculoProfesional encargado, String contexto,
			MovimientoSeguido seguido, Rango rango) {
		Instant alta = haceDias(30, 9);
		Paciente paciente = guardar(new Paciente(cuenta(rut, nombre, activa), encargado, contexto, alta));
		var inicial = ConfiguracionClinica.Datos.INICIALES;
		guardar(new ConfiguracionClinica(paciente, 1, seguido, inicial, encargado, alta));
		if (rango != null) {
			guardar(new ConfiguracionClinica(paciente, 2, seguido, new ConfiguracionClinica.Datos(rango,
				inicial.sesionesSinCambio(), inicial.sesionesConDisminucion(), inicial.sesionesIndicadas(),
				inicial.periodoAdherenciaDias(), inicial.adherenciaVisible(), inicial.factorPermanencia(),
				inicial.factorVelocidad(), inicial.duracionMinimaTramoMs()), encargado, alta));
			LocalDate fecha = LocalDate.ofInstant(alta, CHILE);
			guardar(new Consentimiento(paciente, new Consentimiento.Datos(fecha, Consentimiento.Modalidad.ESCRITO,
				Consentimiento.Titular.PACIENTE, null), encargado, fecha, alta));
		}
		return paciente;
	}

	private Cuenta cuenta(String rut, String nombre, boolean activa) {
		Cuenta cuenta = new Cuenta(rut, nombre, haceDias(90, 9));
		if (activa) {
			cuenta.activar(codificador.encode(CONTRASENA));
		}
		return guardar(cuenta);
	}

	private List<SesionDeEjemplo> leerSesiones() throws IOException {
		try (var datos = new GZIPInputStream(new ClassPathResource("ejemplo/sesiones.json.gz").getInputStream())) {
			return List.of(json.readValue(datos, SesionDeEjemplo[].class));
		}
	}

	private static CuerpoSesion enFecha(CuerpoSesion c, Instant inicio) {
		return new CuerpoSesion(inicio, inicio.plus(Duration.between(c.inicio(), c.fin())), c.articulacion(), c.movimiento(),
			c.lado(), c.repeticionesIndicadas(), c.versionAlgoritmo(), c.parametros(), c.puntos(), c.inercial(),
			c.reconstruccion(), c.metricas(), c.tramos());
	}

	private static Instant haceDias(int dias, int hora) {
		return LocalDate.now(CHILE).minusDays(dias).atTime(hora, 0).atZone(CHILE).toInstant();
	}

	private <T> T guardar(T entidad) {
		em.persist(entidad);
		return entidad;
	}
}
