package cl.kinestial.cuenta;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CuentaRepository extends JpaRepository<Cuenta, UUID> {

	Optional<Cuenta> findByRut(String rut);

	boolean existsByRut(String rut);
}
