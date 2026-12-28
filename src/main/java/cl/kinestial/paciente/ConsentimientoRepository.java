package cl.kinestial.paciente;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ConsentimientoRepository extends JpaRepository<Consentimiento, UUID> {

	@Query("select count(c) > 0 from Consentimiento c where c.paciente.id = :pacienteId and c.revocadoEn is null")
	boolean vigente(UUID pacienteId);

	@Query("select c.paciente.id from Consentimiento c where c.paciente in :pacientes and c.revocadoEn is null")
	Set<UUID> conVigente(Collection<Paciente> pacientes);
}
