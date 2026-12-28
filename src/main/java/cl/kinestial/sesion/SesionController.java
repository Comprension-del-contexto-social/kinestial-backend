package cl.kinestial.sesion;

import cl.kinestial.cuenta.CuentaAutenticada;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/pacientes/{pacienteId}/sesiones/{sesionId}")
class SesionController {

	private final SesionService sesiones;

	SesionController(SesionService sesiones) {
		this.sesiones = sesiones;
	}

	@PutMapping
	ResponseEntity<ResumenSesion> guardar(@AuthenticationPrincipal CuentaAutenticada yo, @PathVariable UUID pacienteId,
			@PathVariable UUID sesionId, @RequestBody CuerpoSesion cuerpo) {
		SesionService.Guardada guardada;
		try {
			guardada = sesiones.guardar(yo, pacienteId, sesionId, cuerpo);
		} catch (DataIntegrityViolationException enParalelo) {
			// El mismo envío llegó dos veces a la vez: el segundo intento ya encuentra la sesión.
			guardada = sesiones.guardar(yo, pacienteId, sesionId, cuerpo);
		}
		return ResponseEntity.status(guardada.nueva() ? HttpStatus.CREATED : HttpStatus.OK).body(guardada.resumen());
	}

	@GetMapping
	ResumenSesion ver(@AuthenticationPrincipal CuentaAutenticada yo, @PathVariable UUID pacienteId, @PathVariable UUID sesionId) {
		return sesiones.ver(yo, pacienteId, sesionId);
	}

	@GetMapping("/captura")
	CuerpoSesion captura(@AuthenticationPrincipal CuentaAutenticada yo, @PathVariable UUID pacienteId, @PathVariable UUID sesionId) {
		return sesiones.captura(yo, pacienteId, sesionId);
	}
}
