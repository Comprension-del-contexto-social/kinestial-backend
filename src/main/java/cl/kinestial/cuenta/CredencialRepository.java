package cl.kinestial.cuenta;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface CredencialRepository extends JpaRepository<CredencialActivacion, UUID> {

	/** Con bloqueo: dos activaciones simultáneas no pueden usar la misma credencial. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select c from CredencialActivacion c where c.hashCredencial = :hash")
	Optional<CredencialActivacion> porHash(String hash);

	/** Las emisiones simultáneas pasan de a una: solo queda vigente la última. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select c from Cuenta c where c.id = :cuentaId")
	Cuenta bloquear(UUID cuentaId);

	@Modifying
	@Query("delete from CredencialActivacion c where c.cuenta.id = :cuentaId and c.usadaEn is null")
	void borrarSinUsar(UUID cuentaId);
}
