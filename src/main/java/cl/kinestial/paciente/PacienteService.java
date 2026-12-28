package cl.kinestial.paciente;

import cl.kinestial.comun.Rechazo;
import cl.kinestial.comun.Texto;
import cl.kinestial.cuenta.CredencialService;
import cl.kinestial.cuenta.CredencialService.CredencialEmitida;
import cl.kinestial.cuenta.Cuenta;
import cl.kinestial.cuenta.CuentaAutenticada;
import cl.kinestial.cuenta.CuentaRepository;
import cl.kinestial.cuenta.Rut;
import cl.kinestial.cuenta.VinculoProfesional;
import cl.kinestial.paciente.MovimientoSeguido.Articulacion;
import cl.kinestial.paciente.MovimientoSeguido.Lado;
import cl.kinestial.paciente.MovimientoSeguido.Movimiento;
import cl.kinestial.sesion.CuerpoSesion.Camara;
import cl.kinestial.sesion.SesionRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class PacienteService {

	private static final ZoneId CHILE = ZoneId.of("America/Santiago");

	enum Relacion { ENCARGADO, ADYACENTE }

	record NuevoPaciente(String rut, String nombre, String contextoClinico, Articulacion articulacion,
			Movimiento movimiento, Lado lado) {
	}

	record PacienteCreado(UUID id, String credencial, Instant expiraEn) {
	}

	record PacienteListado(UUID id, String nombre, Articulacion articulacion, Movimiento movimiento, Lado lado,
			boolean consentimientoVigente, Instant fechaUltimaSesion, Relacion relacion) {
	}

	record UltimaSesion(Instant fecha, int repeticionesIndicadas, Camara camara) {
	}

	record Ficha(UUID id, String nombre, String rut, String contextoClinico, Articulacion articulacion,
			Movimiento movimiento, Lado lado, Relacion relacion, boolean consentimientoVigente, Cuenta.Estado estadoCuenta,
			ConfiguracionClinica.Datos configuracion, UltimaSesion ultimaSesion) {
	}

	private final AccesoPacientes acceso;
	private final PacienteRepository pacientes;
	private final CuentaRepository cuentas;
	private final ConsentimientoRepository consentimientos;
	private final ConfiguracionRepository configuraciones;
	private final SesionRepository sesiones;
	private final CredencialService credenciales;
	private final Clock reloj;

	PacienteService(AccesoPacientes acceso, PacienteRepository pacientes, CuentaRepository cuentas,
			ConsentimientoRepository consentimientos, ConfiguracionRepository configuraciones, SesionRepository sesiones,
			CredencialService credenciales, Clock reloj) {
		this.acceso = acceso;
		this.pacientes = pacientes;
		this.cuentas = cuentas;
		this.consentimientos = consentimientos;
		this.configuraciones = configuraciones;
		this.sesiones = sesiones;
		this.credenciales = credenciales;
		this.reloj = reloj;
	}

	@Transactional(readOnly = true)
	List<PacienteListado> listar(CuentaAutenticada cuenta) {
		VinculoProfesional vinculo = acceso.vinculo(cuenta);
		List<Paciente> propios = pacientes.accesibles(vinculo);
		if (propios.isEmpty()) {
			return List.of();
		}
		Set<UUID> conConsentimiento = consentimientos.conVigente(propios);
		Map<UUID, ConfiguracionClinica> vigentes = configuraciones.vigentes(propios).stream()
			.collect(Collectors.toMap(ConfiguracionClinica::getPacienteId, Function.identity()));
		Map<UUID, Instant> ultimas = sesiones.ultimaFecha(propios.stream().map(Paciente::getCodigoInterno).toList()).stream()
			.collect(Collectors.toMap(SesionRepository.UltimaFecha::codigo, SesionRepository.UltimaFecha::inicio));
		return propios.stream().map(p -> {
			MovimientoSeguido m = vigentes.get(p.getId()).seguido();
			return new PacienteListado(p.getId(), p.getCuenta().getNombre(), m.articulacion(), m.movimiento(), m.lado(),
				conConsentimiento.contains(p.getId()), ultimas.get(p.getCodigoInterno()), relacion(p.esEncargado(vinculo)));
		}).toList();
	}

	@Transactional
	PacienteCreado crear(CuentaAutenticada cuentaEspecialista, NuevoPaciente datos) {
		VinculoProfesional vinculo = acceso.vinculo(cuentaEspecialista);
		if (!Rut.esValido(datos.rut())) {
			throw Rechazo.invalido("El RUT no es válido.");
		}
		var seguido = new MovimientoSeguido(datos.articulacion(), datos.movimiento(), datos.lado());
		String nombre = Texto.obligatorio(datos.nombre(), 120, "El nombre");
		String contexto = Texto.limpio(datos.contextoClinico(), 2000, "El contexto clínico");
		if (cuentas.existsByRut(datos.rut())) {
			throw Rechazo.conflicto("FICHA_NO_CREADA", "No fue posible crear la ficha con ese RUT.");
		}
		Instant ahora = reloj.instant();
		Cuenta cuenta = cuentas.save(new Cuenta(datos.rut(), nombre, ahora));
		Paciente paciente = pacientes.save(new Paciente(cuenta, vinculo, contexto, ahora));
		configuraciones.save(new ConfiguracionClinica(paciente, 1, seguido, ConfiguracionClinica.Datos.INICIALES, vinculo, ahora));
		CredencialEmitida credencial = credenciales.emitir(cuenta, vinculo);
		return new PacienteCreado(paciente.getId(), credencial.credencial(), credencial.expiraEn());
	}

	@Transactional
	Ficha ficha(CuentaAutenticada cuenta, UUID id) {
		var quien = acceso.acceder(cuenta, id);
		acceso.registrar(quien, RegistroAcceso.Accion.VER_FICHA);
		Paciente p = quien.paciente();
		ConfiguracionClinica configuracion = configuraciones.vigente(p);
		MovimientoSeguido m = configuracion.seguido();
		UltimaSesion ultima = sesiones.findFirstByPacienteCodigoOrderByInicioDescIdDesc(p.getCodigoInterno())
			.map(s -> new UltimaSesion(s.getInicio(), s.getRepeticionesIndicadas(), s.getParametros().camara()))
			.orElse(null);
		return new Ficha(p.getId(), p.getCuenta().getNombre(), p.getCuenta().getRut(), p.getContextoClinico(),
			m.articulacion(), m.movimiento(), m.lado(), relacion(quien.esEncargado()), consentimientos.vigente(id),
			p.getCuenta().getEstado(), configuracion.datos(), ultima);
	}

	@Transactional
	void registrarConsentimiento(CuentaAutenticada cuenta, UUID id, Consentimiento.Datos datos) {
		var quien = acceso.acceder(cuenta, id);
		if (consentimientos.vigente(id)) {
			throw Rechazo.conflicto("YA_REGISTRADO", "La ficha ya tiene un consentimiento vigente.");
		}
		consentimientos.save(new Consentimiento(quien.paciente(), datos, quien.vinculo(), LocalDate.now(reloj.withZone(CHILE)), reloj.instant()));
	}

	@Transactional
	CredencialEmitida emitirCredencial(CuentaAutenticada cuenta, UUID id) {
		var quien = acceso.acceder(cuenta, id);
		return credenciales.emitir(quien.paciente().getCuenta(), quien.vinculo());
	}

	@Transactional
	CredencialEmitida restablecerAcceso(CuentaAutenticada cuenta, UUID id) {
		var quien = acceso.acceder(cuenta, id);
		if (!quien.esEncargado()) {
			throw Rechazo.sinPermiso();
		}
		CredencialEmitida credencial = credenciales.restablecer(quien.paciente().getCuenta(), quien.vinculo());
		acceso.registrar(quien, RegistroAcceso.Accion.RESTABLECER_ACCESO);
		return credencial;
	}

	private static Relacion relacion(boolean esEncargado) {
		return esEncargado ? Relacion.ENCARGADO : Relacion.ADYACENTE;
	}
}
