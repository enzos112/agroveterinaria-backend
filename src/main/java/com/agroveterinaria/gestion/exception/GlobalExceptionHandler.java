package com.agroveterinaria.gestion.exception;

import com.agroveterinaria.gestion.security.BloqueoException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException; // <--- 1. IMPORTANTE: AGREGAR ESTE IMPORT
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    // Captura errores de no encontrado
    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<String> handleRuntime(RuntimeException ex) {
        if (ex.getMessage().contains("no encontrado") || ex.getMessage().contains("not found")) {
            return ResponseEntity.status(404).body(ex.getMessage());
        }
        // Limpiamos el mensaje para no mostrar info técnica fea
        return ResponseEntity.status(500).body("Error interno del servidor.");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidationErrors(MethodArgumentNotValidException ex) {
        StringBuilder errors = new StringBuilder();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            errors.append(error.getField()).append(": ").append(error.getDefaultMessage()).append(". ");
        }
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, errors.toString());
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
        // Si es otro error de base de datos
        return ResponseEntity.badRequest().body("Error de integridad de datos en la base de datos.");
    }

}