package ec.edu.uta.ape04.monitor.api;

/** Error uniforme con mensaje en español, igual que en los demás clientes (PWA, React, Windows Forms). */
public class ErrorApi extends Exception {
    public enum Tipo { NO_AUTENTICADO, SIN_PERMISO, NO_ENCONTRADO, VALIDACION, SERVICIO_NO_DISPONIBLE, SIN_CONEXION, TIEMPO_AGOTADO, DESCONOCIDO }

    private final Tipo tipo;
    private final int status;
    private final String codigo;
    private final String traceId;

    public ErrorApi(Tipo tipo, int status, String mensaje, String codigo, String traceId) {
        super(mensaje);
        this.tipo = tipo; this.status = status; this.codigo = codigo; this.traceId = traceId;
    }

    public Tipo tipo() { return tipo; }
    public int status() { return status; }
    public String codigo() { return codigo; }
    public String traceId() { return traceId; }

    /** Fallos que justifican reintentar con retroceso: red, tiempo agotado, 502/503/504. */
    public boolean recuperable() {
        return tipo == Tipo.SIN_CONEXION || tipo == Tipo.TIEMPO_AGOTADO || tipo == Tipo.SERVICIO_NO_DISPONIBLE;
    }

    public String titulo() {
        return switch (tipo) {
            case NO_AUTENTICADO -> "Sesión no válida";
            case SIN_PERMISO -> "Acción no permitida";
            case NO_ENCONTRADO -> "No encontrado";
            case VALIDACION -> "Datos no válidos";
            case SERVICIO_NO_DISPONIBLE -> "Servicio no disponible";
            case SIN_CONEXION -> "Sin conexión";
            case TIEMPO_AGOTADO -> "Tiempo de espera agotado";
            default -> "Error inesperado";
        };
    }

    /** Resumen técnico para el registro de actividad (sin token ni contraseña). */
    public String resumenTecnico() {
        StringBuilder sb = new StringBuilder(status > 0 ? "HTTP " + status : tipo.name());
        if (codigo != null) sb.append(" · ").append(codigo);
        if (traceId != null) sb.append(" · traceId ").append(traceId);
        return sb.toString();
    }
}
