package cl.kinestial.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;

class SessionLifetimeFilterTest {

	@ParameterizedTest
	@CsvSource({ "PT11H59M,false", "PT12H1M,true" })
	void unaSesionNoDuraMasDelMaximo(Duration transcurrido, boolean cerrada) throws Exception {
		var peticion = new MockHttpServletRequest();
		var sesion = new MockHttpSession();
		peticion.setSession(sesion);
		var cadena = new MockFilterChain();
		new SessionLifetimeFilter(Clock.offset(Clock.systemUTC(), transcurrido), Duration.ofHours(12))
			.doFilter(peticion, new MockHttpServletResponse(), cadena);
		assertThat(sesion.isInvalid()).isEqualTo(cerrada);
		assertThat(cadena.getRequest()).as("la petición sigue su curso").isNotNull();
	}
}
