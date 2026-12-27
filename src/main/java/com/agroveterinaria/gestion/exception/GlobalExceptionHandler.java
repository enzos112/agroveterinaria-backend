package com.agroveterinaria.gestion.exception;

import com.agroveterinaria.gestion.security.BloqueoException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException; // <--- 1. IMPORTANTE: AGREGAR ESTE IMPORT
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.sql.SQLException;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    // Captura errores de no encontrado
    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<String> handleRuntime(RuntimeException ex) {
        // Solo RuntimeException a secas: las de las librerías traen texto técnico
        if (ex.getClass() == RuntimeException.class && ex.getMessage() != null
                && ex.getMessage().toLowerCase().matches(".*(no encontrad[oa]|no existe).*")) {
            return ResponseEntity.status(404).body(ex.getMessage());
        }
        // El detalle técnico va al registro, no a la pantalla
        log.error("Error no controlado", ex);
        return ResponseEntity.status(500).body("Error interno del servidor.");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidationErrors(MethodArgumentNotValidException ex) {
        return datosInvalidos(ex.getBindingResult().getAllErrors().stream().map(GlobalExceptionHandler::mensaje));
    }

    // La entidad se revisa al guardar o recién al confirmar; en ese caso llega envuelta
    @ExceptionHandler({ConstraintViolationException.class, TransactionSystemException.class})
    public ProblemDetail handleEntidadInvalida(RuntimeException ex) {
        Throwable causa = ex instanceof TransactionSystemException t ? t.getMostSpecificCause() : ex;
        if (causa instanceof ConstraintViolationException c) {
            return datosInvalidos(c.getConstraintViolations().stream().map(GlobalExceptionHandler::mensaje));
        }
        return handleGeneralException(ex);
    }

    private static ProblemDetail datosInvalidos(Stream<String> mensajes) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, mensajes.distinct().sorted().collect(Collectors.joining(". ", "", ".")));
    }

    private static String mensaje(ObjectError error) {
        return error instanceof FieldError campo && error.contains(ConstraintViolation.class)
                ? mensaje(error.unwrap(ConstraintViolation.class), campo.getField()) : error.getDefaultMessage();
    }

    private static String mensaje(ConstraintViolation<?> error) {
        return mensaje(error, error.getPropertyPath().toString());
    }

    /** Sin mensaje propio sale uno genérico («no debe ser nulo») que no se entiende sin el nombre del campo. */
    private static String mensaje(ConstraintViolation<?> error, String campo) {
        return error.getMessageTemplate().startsWith("{") ? campo + ": " + error.getMessage() : error.getMessage();
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class, HttpMediaTypeNotSupportedException.class})
    public ResponseEntity<String> handleFormatoInvalido(Exception ex) {
        return ResponseEntity.badRequest().body("Faltan datos o alguno no tiene el formato correcto.");
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<String> handleRutaDesconocida(NoResourceFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Esa dirección no existe en el sistema.");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<String> handleMetodo(HttpRequestMethodNotSupportedException ex) {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).headers(ex.getHeaders()).body("Esa operación no está permitida aquí.");
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleGeneralException(Exception ex) {
        // El detalle técnico va al registro, no a la pantalla
        log.error("Error no controlado", ex);
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Error interno del servidor.");
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<String> handleIngreso(AuthenticationException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ex instanceof DisabledException
                ? "Tu usuario está desactivado. Habla con el administrador."
                : "Usuario o contraseña incorrectos.");
    }

    @ExceptionHandler(BloqueoException.class)
    public ProblemDetail handleBloqueo(BloqueoException ex) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage());
        problema.setProperty("segundos", ex.getSegundos());
        return problema;
    }

    // Otra operación tocó el mismo stock, caja o cliente justo antes
    @ExceptionHandler(ConcurrencyFailureException.class)
    public ResponseEntity<String> handleConcurrencia(ConcurrencyFailureException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body("Se registró otra operación en ese mismo momento. Vuelve a intentar.");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> handleIllegalArgument(IllegalArgumentException ex) {
        // Devuelve HTTP 400 y el mensaje de texto directo
        return ResponseEntity.badRequest().body(ex.getMessage());
    }

    // 2. AGREGAR ESTE BLOQUE NUEVO PARA ATRAPAR DUPLICADOS DE SQL
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<String> handleDBViolation(DataIntegrityViolationException ex) {
        // Verificamos si el error interno menciona "Duplicate entry"
        if (ex.getMessage() != null && ex.getMessage().contains("Duplicate entry")) {
            return ResponseEntity.badRequest().body("Error: Ya existe un registro con ese nombre o identificador.");
        }
        // Se quiso borrar algo con registros que dependen de él: 1451 en MySQL, 23503 en H2 (pruebas)
        if (ex.getMostSpecificCause() instanceof SQLException sql && (sql.getErrorCode() == 1451 || sql.getErrorCode() == 23503)) {
            return ResponseEntity.badRequest().body("No se puede eliminar porque ya se usa en otros registros.");
        }
        // Si es otro error de base de datos
        log.error("Error de integridad", ex);
        return ResponseEntity.badRequest().body("Error de integridad de datos en la base de datos.");
    }

}