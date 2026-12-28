package cl.kinestial.sesion;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SesionRepository extends JpaRepository<Sesion, UUID> {

	record UltimaFecha(UUID codigo, Instant inicio) {
	}

	/** De la más antigua a la más reciente. */
	List<Sesion> findByPacienteCodigoOrderByInicioAscIdAsc(UUID pacienteCodigo);

	Optional<Sesion> findFirstByPacienteCodigoOrderByInicioDescIdDesc(UUID pacienteCodigo);

	Optional<Sesion> findByIdAndPacienteCodigo(UUID id, UUID pacienteCodigo);

	@Query("""
		select new cl.kinestial.sesion.SesionRepository$UltimaFecha(s.pacienteCodigo, max(s.inicio))
		from Sesion s where s.pacienteCodigo in :codigos group by s.pacienteCodigo""")
	List<UltimaFecha> ultimaFecha(Collection<UUID> codigos);
}
