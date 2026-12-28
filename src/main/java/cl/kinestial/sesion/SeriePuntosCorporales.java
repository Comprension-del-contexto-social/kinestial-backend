package cl.kinestial.sesion;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Puntos 11 a 32 de cada fotograma. Nunca la imagen (D8). */
@Entity
@Table(schema = "movimiento")
public class SeriePuntosCorporales {

	@Id
	private UUID sesionId;
	@JdbcTypeCode(SqlTypes.JSON)
	private List<CuerpoSesion.FotogramaPuntos> puntos;

	protected SeriePuntosCorporales() {
	}

	SeriePuntosCorporales(UUID sesionId, List<CuerpoSesion.FotogramaPuntos> puntos) {
		this.sesionId = sesionId;
		this.puntos = puntos;
	}

	List<CuerpoSesion.FotogramaPuntos> getPuntos() {
		return puntos;
	}
}
