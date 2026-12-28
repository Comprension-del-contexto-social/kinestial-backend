package cl.kinestial.sesion;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Lo que se dibuja: vértices y ángulo de cada fotograma (RF-04). */
@Entity
@Table(schema = "movimiento")
public class ReconstruccionGeometrica {

	@Id
	private UUID sesionId;
	@JdbcTypeCode(SqlTypes.JSON)
	private List<CuerpoSesion.Fotograma> fotogramas;

	protected ReconstruccionGeometrica() {
	}

	ReconstruccionGeometrica(UUID sesionId, List<CuerpoSesion.Fotograma> fotogramas) {
		this.sesionId = sesionId;
		this.fotogramas = fotogramas;
	}

	List<CuerpoSesion.Fotograma> getFotogramas() {
		return fotogramas;
	}
}
