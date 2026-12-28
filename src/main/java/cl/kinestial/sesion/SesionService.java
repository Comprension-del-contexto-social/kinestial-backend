package cl.kinestial.sesion;

import cl.kinestial.comun.Rechazo;
import cl.kinestial.cuenta.CuentaAutenticada;
import cl.kinestial.cuenta.VinculoProfesional;
import cl.kinestial.cuenta.VinculoRepository;
import cl.kinestial.paciente.AccesoPacientes;
import cl.kinestial.paciente.ConfiguracionRepository;
import cl.kinestial.paciente.ConsentimientoRepository;
import cl.kinestial.paciente.Paciente;
import cl.kinestial.paciente.RegistroAcceso;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.util.Comparator;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SesionService {

	record Guardada(boolean nueva, ResumenSesion resumen) {
	}

	private final AccesoPacientes acceso;
	private final ConsentimientoRepository consentimientos;
	private final ConfiguracionRepository configuraciones;
	private final SesionRepository sesiones;
	private final VinculoRepository vinculos;
	private final EntityManager em;
	private final Clock reloj;

	SesionService(AccesoPacientes acceso, ConsentimientoRepository consentimientos, ConfiguracionRepository configuraciones,
			SesionRepository sesiones, VinculoRepository vinculos, EntityManager em, Clock reloj) {
		this.acceso = acceso;
		this.consentimientos = consentimientos;
		this.configuraciones = configuraciones;
		this.sesiones = sesiones;
		this.vinculos = vinculos;
		this.em = em;
		this.reloj = reloj;
	}

	/** Repetir el envío es seguro: una sesión que ya existe se devuelve sin cambios (T6). */
	@Transactional
	Guardada guardar(CuentaAutenticada cuenta, UUID pacienteId, UUID sesionId, CuerpoSesion cuerpo) {
		var quien = acceso.acceder(cuenta, pacienteId);
		Paciente paciente = quien.paciente();
		if (!consentimientos.vigente(pacienteId)) {
			throw new Rechazo(HttpStatus.FORBIDDEN, "CONSENTIMIENTO_REQUERIDO", "La ficha no tiene un consentimiento vigente.");
		}
		var existente = sesiones.findById(sesionId);
		if (existente.isPresent()) {
			if (!existente.get().getPacienteCodigo().equals(paciente.getCodigoInterno())) {
				throw Rechazo.conflicto("CONFLICTO", "La sesión no se pudo guardar con ese identificador.");
			}
			return new Guardada(false, resumen(existente.get()));
		}
		ValidadorSesion.validar(cuerpo, configuraciones.vigente(paciente).seguido(), reloj.instant());
		return new Guardada(true, resumen(persistir(sesionId, paciente, quien.vinculo(), cuerpo)));
	}

	public Sesion persistir(UUID id, Paciente paciente, VinculoProfesional especialista, CuerpoSesion cuerpo) {
		// Se escribe primero: si el mismo envío llegó en paralelo, choca aquí y no en las series.
		Sesion sesion = sesiones.saveAndFlush(new Sesion(id, paciente, especialista, cuerpo, reloj.instant()));
		em.persist(new SeriePuntosCorporales(id, cuerpo.puntos()));
		em.persist(new ReconstruccionGeometrica(id, cuerpo.reconstruccion()));
		if (cuerpo.inercial() != null) {
			em.persist(new SerieInercial(id, cuerpo.inercial()));
		}
		return sesion;
	}

	@Transactional
	ResumenSesion ver(CuentaAutenticada cuenta, UUID pacienteId, UUID sesionId) {
		return resumen(abrir(cuenta, pacienteId, sesionId));
	}

	/** La sesión con el mismo formato con que se guardó, para regenerarla (RF-06). */
	@Transactional
	CuerpoSesion captura(CuentaAutenticada cuenta, UUID pacienteId, UUID sesionId) {
		Sesion s = abrir(cuenta, pacienteId, sesionId);
		var seguido = s.seguido();
		var inercial = em.find(SerieInercial.class, sesionId);
		var tramos = s.getTramos().stream().map(TramoDificultad::comoTramo)
			.sorted(Comparator.comparing(CuerpoSesion.Tramo::repeticion).thenComparing(CuerpoSesion.Tramo::desde)).toList();
		return new CuerpoSesion(s.getInicio(), s.getFin(), seguido.articulacion(), seguido.movimiento(), seguido.lado(),
			s.getRepeticionesIndicadas(), s.getVersionAlgoritmo(), s.getParametros(),
			em.find(SeriePuntosCorporales.class, sesionId).getPuntos(), inercial == null ? null : inercial.getMuestras(),
			em.find(ReconstruccionGeometrica.class, sesionId).getFotogramas(), s.metricas(), tramos);
	}

	/** Para el propio paciente, que solo llega a las suyas. */
	@Transactional(readOnly = true)
	public ResumenSesion verPropia(Paciente paciente, UUID sesionId) {
		return resumen(sesiones.findByIdAndPacienteCodigo(sesionId, paciente.getCodigoInterno()).orElseThrow(Rechazo::noExiste));
	}

	private Sesion abrir(CuentaAutenticada cuenta, UUID pacienteId, UUID sesionId) {
		var quien = acceso.acceder(cuenta, pacienteId);
		Sesion sesion = sesiones.findByIdAndPacienteCodigo(sesionId, quien.paciente().getCodigoInterno())
			.orElseThrow(Rechazo::noExiste);
		acceso.registrar(quien, RegistroAcceso.Accion.VER_SESION);
		return sesion;
	}

	private ResumenSesion resumen(Sesion sesion) {
		var especialista = vinculos.findById(sesion.getEspecialistaVinculoId()).orElseThrow();
		return ResumenSesion.de(sesion, especialista, em.find(ReconstruccionGeometrica.class, sesion.getId()).getFotogramas());
	}
}
