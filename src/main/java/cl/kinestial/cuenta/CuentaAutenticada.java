package cl.kinestial.cuenta;

import java.io.Serializable;
import java.util.UUID;

/** Lo único que guarda la sesión de servidor. Los permisos se consultan en cada petición. */
public record CuentaAutenticada(UUID cuentaId, int versionAcceso) implements Serializable {
}
