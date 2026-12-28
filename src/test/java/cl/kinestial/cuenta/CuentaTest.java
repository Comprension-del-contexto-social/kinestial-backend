package cl.kinestial.cuenta;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CuentaTest {

	@ParameterizedTest
	@CsvSource({ "12345678-5,true", "11111111-1,true", "10000013-K,true", "12345678-9,false", "12.345.678-5,false",
		"10000013-k,false", "123456-0,false", "'',false", "' 12345678-5',false", "١٢٣٤٥٦٧٨-5,false" })
	void rut(String rut, boolean valido) {
		assertThat(Rut.esValido(rut)).isEqualTo(valido);
	}

	@Test
	void elLimitadorDetieneAlQuintoFalloYSeLiberaConElTiempo() {
		var reloj = new RelojManual();
		var limitador = new LimitadorIntentos(reloj);
		for (int i = 0; i < 4; i++) {
			limitador.fallo("a");
		}
		assertThat(limitador.detenido("a")).isFalse();
		limitador.fallo("a");
		assertThat(limitador.detenido("a")).isTrue();
		assertThat(limitador.detenido("b")).isFalse();
		reloj.ahora = reloj.ahora.plus(LimitadorIntentos.ESPERA).plusSeconds(1);
		assertThat(limitador.detenido("a")).isFalse();
		limitador.fallo("a");
		assertThat(limitador.detenido("a")).as("la cuenta parte de cero").isFalse();
	}

	private static class RelojManual extends Clock {

		private Instant ahora = Instant.EPOCH;

		@Override
		public Instant instant() {
			return ahora;
		}

		@Override
		public ZoneId getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(ZoneId zona) {
			return this;
		}
	}
}
