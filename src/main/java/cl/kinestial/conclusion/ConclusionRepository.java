package cl.kinestial.conclusion;

import cl.kinestial.cuenta.VinculoProfesional;
import cl.kinestial.paciente.Paciente;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface ConclusionRepository extends JpaRepository<ConclusionClinica, UUID> {

	String CON_AUTOR = "select c from ConclusionClinica c join fetch c.autorVinculo v join fetch v.cuenta where c.paciente = :paciente ";
	String RECIENTES = " order by coalesce(c.publicadaEn, c.creadaEn) desc, c.id";

	/** Publicadas de todos y borradores propios: un borrador lo ve solo su autor. */
	@Query(CON_AUTOR + "and (c.estado = PUBLICADA or v = :lector)" + RECIENTES)
	List<ConclusionClinica> visibles(Paciente paciente, VinculoProfesional lector);

	/** Lo único que llega al panel del paciente (RF-08). */
	@Query(CON_AUTOR + "and c.estado = PUBLICADA" + RECIENTES)
	List<ConclusionClinica> publicadas(Paciente paciente);

	/** Con bloqueo: editar y publicar a la vez no puede alterar una conclusión ya publicada. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select c from ConclusionClinica c where c.id = :id and c.paciente = :paciente and c.autorVinculo = :autor")
	Optional<ConclusionClinica> propia(UUID id, Paciente paciente, VinculoProfesional autor);
}
