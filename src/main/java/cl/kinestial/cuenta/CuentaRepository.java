package cl.kinestial.cuenta;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CuentaRepository extends JpaRepository<Cuenta, UUID> {

	Optional<Cuenta> findByRut(String rut);

	boolean existsByRut(String rut);

	@Query("select count(c) > 0 from Cuenta c where c.id = :id and c.versionAcceso = :version")
	boolean accesoVigente(UUID id, int version);
}
