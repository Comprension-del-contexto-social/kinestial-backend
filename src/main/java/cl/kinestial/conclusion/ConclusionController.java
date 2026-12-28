package cl.kinestial.conclusion;

import cl.kinestial.cuenta.CuentaAutenticada;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/pacientes/{pacienteId}/conclusiones")
class ConclusionController {

	private final ConclusionService conclusiones;

	ConclusionController(ConclusionService conclusiones) {
		this.conclusiones = conclusiones;
	}

	@GetMapping
	List<ConclusionService.Conclusion> listar(@AuthenticationPrincipal CuentaAutenticada yo, @PathVariable UUID pacienteId) {
		return conclusiones.listar(yo, pacienteId);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	ConclusionService.Conclusion crear(@AuthenticationPrincipal CuentaAutenticada yo, @PathVariable UUID pacienteId,
			@RequestBody ConclusionService.NuevaConclusion datos) {
		return conclusiones.crear(yo, pacienteId, datos);
	}

	@PutMapping("/{id}")
	ConclusionService.Conclusion editar(@AuthenticationPrincipal CuentaAutenticada yo, @PathVariable UUID pacienteId,
			@PathVariable UUID id, @RequestBody ConclusionService.TextoConclusion datos) {
		return conclusiones.editar(yo, pacienteId, id, datos);
	}

	@PostMapping("/{id}/publicar")
	ConclusionService.Conclusion publicar(@AuthenticationPrincipal CuentaAutenticada yo, @PathVariable UUID pacienteId,
			@PathVariable UUID id) {
		return conclusiones.publicar(yo, pacienteId, id);
	}
}
