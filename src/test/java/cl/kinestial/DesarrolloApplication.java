package cl.kinestial;

import org.springframework.boot.SpringApplication;

/** Backend con PostgreSQL embebido y datos de ejemplo: `./mvnw spring-boot:test-run`. */
class DesarrolloApplication {

	public static void main(String[] args) {
		SpringApplication.from(KinestialApplication::main).with(PostgresEmbebido.class).withAdditionalProfiles("ejemplo").run(args);
	}
}
