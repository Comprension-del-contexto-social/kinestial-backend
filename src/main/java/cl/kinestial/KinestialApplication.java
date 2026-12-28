package cl.kinestial;

import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class KinestialApplication {

	public static void main(String[] args) {
		SpringApplication.run(KinestialApplication.class, args);
	}

	@Bean
	Clock reloj() {
		return Clock.systemUTC();
	}
}
