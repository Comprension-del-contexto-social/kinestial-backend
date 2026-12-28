package cl.kinestial.config;

import cl.kinestial.comun.Rechazo;
import cl.kinestial.comun.Rechazo.CuerpoError;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Da a todos los errores el formato del contrato, sin detalles internos. */
@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

	@ExceptionHandler
	ResponseEntity<CuerpoError> rechazo(Rechazo rechazo) {
		return ResponseEntity.status(rechazo.estado()).body(rechazo.cuerpo());
	}

	/** Un identificador mal formado no corresponde a nada. */
	@ExceptionHandler
	ResponseEntity<CuerpoError> identificadorInvalido(MethodArgumentTypeMismatchException error) {
		return rechazo(Rechazo.noExiste());
	}

	/** Dos peticiones simultáneas chocaron en una restricción única. */
	@ExceptionHandler
	ResponseEntity<CuerpoError> conflicto(DataIntegrityViolationException error) {
		return rechazo(Rechazo.conflicto("CONFLICTO", "Los datos cambiaron mientras tanto. Recarga e intenta de nuevo."));
	}

	/** Solo se registra el tipo y el lugar: el mensaje puede traer datos personales. */
	@ExceptionHandler
	ResponseEntity<CuerpoError> inesperado(Exception error) {
		StackTraceElement lugar = error.getStackTrace().length > 0 ? error.getStackTrace()[0] : null;
		log.error("Error inesperado: {} en {}", error.getClass().getName(), lugar);
		return ResponseEntity.internalServerError()
			.body(new CuerpoError("ERROR_INTERNO", "El servidor no pudo completar la acción."));
	}

	@Override
	protected ResponseEntity<Object> handleExceptionInternal(
			Exception error, Object cuerpo, HttpHeaders cabeceras, HttpStatusCode estado, WebRequest peticion) {
		CuerpoError respuesta = switch (HttpStatus.valueOf(estado.value())) {
			case NOT_FOUND -> Rechazo.noExiste().cuerpo();
			case BAD_REQUEST -> Rechazo.invalido("Los datos no tienen el formato esperado.").cuerpo();
			default -> new CuerpoError("PETICION_NO_ADMITIDA", "No fue posible completar la acción.");
		};
		return ResponseEntity.status(estado).headers(cabeceras).body(respuesta);
	}
}
