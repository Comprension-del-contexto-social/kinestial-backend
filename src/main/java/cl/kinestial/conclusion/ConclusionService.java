package cl.kinestial.conclusion;

import cl.kinestial.comun.Rechazo;
import cl.kinestial.comun.Texto;
import cl.kinestial.cuenta.CuentaAutenticada;
import cl.kinestial.paciente.AccesoPacientes;
import cl.kinestial.paciente.AccesoPacientes.Acceso;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class ConclusionService {

	record NuevaConclusion(String observacion, String indicaciones, UUID adheridaA, Boolean publicar) {
	}

	record TextoConclusion(String observacion, String indicaciones, UUID adheridaA) {
	}

	record Autor(String nombre, String especialidad, boolean esEncargado) {
	}

	record Conclusion(UUID id, Autor autor, UUID adheridaA, String observacion, String indicaciones,
			ConclusionClinica.Estado estado, Instant fecha) {

		static Conclusion de(ConclusionClinica c) {
			var autor = c.getAutorVinculo();
			return new Conclusion(c.getId(), new Autor(autor.getNombre(), autor.getEspecialidad(), c.esDelEncargado()),
				c.getAdheridaAId(), c.getObservacion(), c.getIndicaciones(), c.getEstado(), c.getFecha());
		}
	}

	private static final int LARGO = 4000;

	private final AccesoPacientes acceso;
	private final ConclusionRepository conclusiones;
	private final Clock reloj;

	ConclusionService(AccesoPacientes acceso, ConclusionRepository conclusiones, Clock reloj) {
		this.acceso = acceso;
		this.conclusiones = conclusiones;
		this.reloj = reloj;
	}

	@Transactional(readOnly = true)
	List<Conclusion> listar(CuentaAutenticada cuenta, UUID pacienteId) {
		Acceso quien = acceso.acceder(cuenta, pacienteId);
		return conclusiones.visibles(quien.paciente(), quien.vinculo()).stream().map(Conclusion::de).toList();
	}

	@Transactional
	Conclusion crear(CuentaAutenticada cuenta, UUID pacienteId, NuevaConclusion datos) {
		Acceso quien = acceso.acceder(cuenta, pacienteId);
		var nueva = new ConclusionClinica(quien.paciente(), quien.vinculo(), reloj.instant());
		escribir(nueva, quien, new TextoConclusion(datos.observacion(), datos.indicaciones(), datos.adheridaA()));
		if (Boolean.TRUE.equals(datos.publicar())) {
			nueva.publicar(reloj.instant());
		}
		return Conclusion.de(conclusiones.save(nueva));
	}

	@Transactional
	Conclusion editar(CuentaAutenticada cuenta, UUID pacienteId, UUID id, TextoConclusion datos) {
		Acceso quien = acceso.acceder(cuenta, pacienteId);
		return Conclusion.de(escribir(borrador(quien, id), quien, datos));
	}

	@Transactional
	Conclusion publicar(CuentaAutenticada cuenta, UUID pacienteId, UUID id) {
		return Conclusion.de(borrador(acceso.acceder(cuenta, pacienteId), id).publicar(reloj.instant()));
	}

	private ConclusionClinica borrador(Acceso quien, UUID id) {
		var conclusion = conclusiones.propia(id, quien.paciente(), quien.vinculo()).orElseThrow(Rechazo::noExiste);
		if (conclusion.estaPublicada()) {
			throw Rechazo.conflicto("YA_PUBLICADA", "La conclusión ya está publicada.");
		}
		return conclusion;
	}

	private ConclusionClinica escribir(ConclusionClinica conclusion, Acceso quien, TextoConclusion datos) {
		String observacion = Texto.limpio(datos.observacion(), LARGO, "La observación");
		String indicaciones = Texto.limpio(datos.indicaciones(), LARGO, "El texto de indicaciones");
		if (observacion.isEmpty() && indicaciones.isEmpty()) {
			throw Rechazo.invalido("Escribe al menos uno de los dos textos.");
		}
		if (datos.adheridaA() != null && (quien.esEncargado() || !esPublicadaDelEncargado(quien, datos.adheridaA()))) {
			throw Rechazo.invalido("La conclusión a la que se adhiere no es válida.");
		}
		return conclusion.escribir(observacion, indicaciones, datos.adheridaA());
	}

	private boolean esPublicadaDelEncargado(Acceso quien, UUID id) {
		return conclusiones.publicadas(quien.paciente()).stream().anyMatch(c -> c.getId().equals(id) && c.esDelEncargado());
	}
}
