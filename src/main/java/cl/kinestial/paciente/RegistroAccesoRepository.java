package cl.kinestial.paciente;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface RegistroAccesoRepository extends JpaRepository<RegistroAcceso, UUID> {
}
