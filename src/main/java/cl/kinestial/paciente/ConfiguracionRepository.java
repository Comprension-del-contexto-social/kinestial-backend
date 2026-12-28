package cl.kinestial.paciente;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ConfiguracionRepository extends JpaRepository<ConfiguracionClinica, UUID> {

	/** De la más antigua a la vigente. */
	@Query("""
		select c from ConfiguracionClinica c join fetch c.autorVinculo v join fetch v.cuenta
		where c.paciente.id = :pacienteId order by c.version""")
	List<ConfiguracionClinica> versiones(UUID pacienteId);

	@Query("""
		select c from ConfiguracionClinica c where c.paciente in :pacientes
		and c.version = (select max(o.version) from ConfiguracionClinica o where o.paciente = c.paciente)""")
	List<ConfiguracionClinica> vigentes(Collection<Paciente> pacientes);

	default ConfiguracionClinica vigente(Paciente paciente) {
		return vigentes(List.of(paciente)).getFirst();
	}
}
