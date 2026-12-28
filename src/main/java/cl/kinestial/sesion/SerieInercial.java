package cl.kinestial.sesion;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Existe solo si la sesión tuvo sensor. */
@Entity
@Table(schema = "movimiento")
public class SerieInercial {

	@Id
	private UUID sesionId;
	@JdbcTypeCode(SqlTypes.JSON)
	private List<CuerpoSesion.Muestra> muestras;

	protected SerieInercial() {
	}

	SerieInercial(UUID sesionId, List<CuerpoSesion.Muestra> muestras) {
		this.sesionId = sesionId;
		this.muestras = muestras;
	}

	List<CuerpoSesion.Muestra> getMuestras() {
		return muestras;
	}
}
