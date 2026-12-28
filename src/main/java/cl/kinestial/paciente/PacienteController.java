package cl.kinestial.paciente;

import cl.kinestial.cuenta.CredencialService.CredencialEmitida;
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
@RequestMapping("/api/pacientes")
class PacienteController {

	private final PacienteService pacientes;
	private final ConfiguracionService configuraciones;

	PacienteController(PacienteService pacientes, ConfiguracionService configuraciones) {
		this.pacientes = pacientes;
		this.configuraciones = configuraciones;
	}

	@GetMapping
	List<PacienteService.PacienteListado> listar(@AuthenticationPrincipal CuentaAutenticada yo) {
		return pacientes.listar(yo);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	PacienteService.PacienteCreado crear(@AuthenticationPrincipal CuentaAutenticada yo, @RequestBody PacienteService.NuevoPaciente datos) {
		return pacientes.crear(yo, datos);
	}

	@GetMapping("/{id}")
	PacienteService.Ficha ficha(@AuthenticationPrincipal CuentaAutenticada yo, @PathVariable UUID id) {
		return pacientes.ficha(yo, id);
	}

	@PostMapping("/{id}/consentimiento")
	@ResponseStatus(HttpStatus.CREATED)
	Consentimiento.Datos consentimiento(@AuthenticationPrincipal CuentaAutenticada yo, @PathVariable UUID id,
			@RequestBody Consentimiento.Datos datos) {
		pacientes.registrarConsentimiento(yo, id, datos);
		return datos;
	}

	@PostMapping("/{id}/credencial")
	@ResponseStatus(HttpStatus.CREATED)
	CredencialEmitida credencial(@AuthenticationPrincipal CuentaAutenticada yo, @PathVariable UUID id) {
		return pacientes.emitirCredencial(yo, id);
	}

	@PostMapping("/{id}/restablecimiento")
	@ResponseStatus(HttpStatus.CREATED)
	CredencialEmitida restablecimiento(@AuthenticationPrincipal CuentaAutenticada yo, @PathVariable UUID id) {
		return pacientes.restablecerAcceso(yo, id);
	}

	@GetMapping("/{id}/configuracion")
	ConfiguracionService.Historial configuracion(@AuthenticationPrincipal CuentaAutenticada yo, @PathVariable UUID id) {
		return configuraciones.historial(yo, id);
	}

	@PutMapping("/{id}/configuracion")
	ConfiguracionClinica.Datos configurar(@AuthenticationPrincipal CuentaAutenticada yo, @PathVariable UUID id,
			@RequestBody ConfiguracionClinica.Datos datos) {
		return configuraciones.guardar(yo, id, datos);
	}
}
