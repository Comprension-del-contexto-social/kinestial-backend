package cl.kinestial.paciente;

import cl.kinestial.cuenta.VinculoProfesional;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PacienteRepository extends JpaRepository<Paciente, UUID> {

	/** Propios o de un encargado que lo tiene como adyacente, siempre dentro de su institución. */
	String ACCESIBLES = """
		select p from Paciente p join fetch p.cuenta
		where p.institucion = :#{#vinculo.institucion}
		and (p.encargadoVinculo = :vinculo or exists (
			select 1 from EspecialistaAdyacente a
			where a.encargadoVinculo = p.encargadoVinculo and a.adyacenteVinculo = :vinculo and a.revocadoEn is null))
		""";

	@Query(ACCESIBLES + " order by p.cuenta.nombre, p.id")
	List<Paciente> accesibles(VinculoProfesional vinculo);

	@Query(ACCESIBLES + " and p.id = :id")
	Optional<Paciente> accesible(UUID id, VinculoProfesional vinculo);

	@Query("select p from Paciente p join fetch p.cuenta c where c.id = :cuentaId and c.estado = ACTIVA")
	Optional<Paciente> deCuenta(UUID cuentaId);
}
