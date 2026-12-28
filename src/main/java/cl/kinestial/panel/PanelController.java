package cl.kinestial.panel;

import cl.kinestial.cuenta.CuentaAutenticada;
import cl.kinestial.sesion.ResumenSesion;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/mi-panel")
class PanelController {

	private final PanelService panel;

	PanelController(PanelService panel) {
		this.panel = panel;
	}

	@GetMapping
	PanelService.Panel ver(@AuthenticationPrincipal CuentaAutenticada yo) {
		return panel.panel(yo);
	}

	@GetMapping("/historial")
	PanelService.Historial historial(@AuthenticationPrincipal CuentaAutenticada yo) {
		return panel.historial(yo);
	}

	@GetMapping("/sesiones/{sesionId}")
	ResumenSesion sesion(@AuthenticationPrincipal CuentaAutenticada yo, @PathVariable UUID sesionId) {
		return panel.sesion(yo, sesionId);
	}
}
