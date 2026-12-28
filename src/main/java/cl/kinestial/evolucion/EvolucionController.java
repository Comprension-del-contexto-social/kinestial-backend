package cl.kinestial.evolucion;

import cl.kinestial.cuenta.CuentaAutenticada;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/pacientes/{pacienteId}/evolucion")
class EvolucionController {

	private final EvolucionService evolucion;

	EvolucionController(EvolucionService evolucion) {
		this.evolucion = evolucion;
	}

	@GetMapping
	EvolucionService.Evolucion ver(@AuthenticationPrincipal CuentaAutenticada yo, @PathVariable UUID pacienteId) {
		return evolucion.evolucion(yo, pacienteId);
	}
}
