package cl.kinestial.cuenta;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface VinculoRepository extends JpaRepository<VinculoProfesional, UUID> {

	/** Se consulta en cada petición: al revocar un vínculo, el acceso se pierde de inmediato. */
	@Query("""
		select v from VinculoProfesional v join fetch v.cuenta c join fetch v.institucion
		where c.id = :cuentaId and v.activo and c.estado = ACTIVA""")
	Optional<VinculoProfesional> activoDe(UUID cuentaId);

	boolean existsByCuentaId(UUID cuentaId);
}
