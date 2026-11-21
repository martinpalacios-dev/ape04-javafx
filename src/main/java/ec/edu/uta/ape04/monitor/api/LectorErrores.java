package ec.edu.uta.ape04.monitor.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Lector tolerante del formato REAL de errores:
 * problem+json {title,status,detail,codigo,traceId}, solo {title,status} del filtro de seguridad,
 * HTML de NGINX en un 502 y {"error":"invalid_grant"} del login.
 */
public final class LectorErrores {
    private static final ObjectMapper JSON = new ObjectMapper();
    public static final String MSJ_SIN_CONEXION = "No se pudo conectar con el servidor. Verifique que NGINX y los servicios estén en ejecución.";
    public static final String MSJ_TIEMPO = "El servidor tardó más de 10 segundos en responder.";

    private LectorErrores() { }

    public static ErrorApi leer(int status, String cuerpo, boolean esLogin) {
        String detail = null, codigo = null, title = null, traceId = null;
        String texto = cuerpo == null ? "" : cuerpo.trim();
        if (texto.startsWith("{")) {
            try {
                JsonNode j = JSON.readTree(texto);
                detail = cadena(j, "detail"); if (detail == null) detail = cadena(j, "error_description");
                codigo = cadena(j, "codigo"); if (codigo == null) codigo = cadena(j, "error");
                title = cadena(j, "title");
                traceId = cadena(j, "traceId");
            } catch (Exception ignored) { /* HTML o texto: se usa solo el estado HTTP */ }
        }
        if (esLogin && (status == 400 || status == 401)) {
            return new ErrorApi(ErrorApi.Tipo.NO_AUTENTICADO, status, "Usuario o contraseña incorrectos.", codigo, traceId);
        }
        ErrorApi.Tipo tipo = clasificar(status);
        String mensaje = switch (tipo) {
            case NO_AUTENTICADO -> "Su sesión venció o no es válida. Inicie sesión de nuevo.";
            case SIN_PERMISO -> "Su rol no permite esta consulta.";
            case NO_ENCONTRADO -> detail != null ? detail : "No se encontró el recurso.";
            case VALIDACION -> detail != null ? detail : "Los datos enviados no son válidos.";
            case SERVICIO_NO_DISPONIBLE -> "El servicio no está disponible. Intente de nuevo en unos segundos.";
            default -> detail != null ? detail : title != null ? title : "El servidor respondió con el código " + status + ".";
        };
        return new ErrorApi(tipo, status, mensaje, codigo, traceId);
    }

    static ErrorApi.Tipo clasificar(int status) {
        if (status == 401) return ErrorApi.Tipo.NO_AUTENTICADO;
        if (status == 403) return ErrorApi.Tipo.SIN_PERMISO;
        if (status == 404) return ErrorApi.Tipo.NO_ENCONTRADO;
        if (status == 400 || status == 422) return ErrorApi.Tipo.VALIDACION;
        if (status >= 500) return ErrorApi.Tipo.SERVICIO_NO_DISPONIBLE;
        return ErrorApi.Tipo.DESCONOCIDO;
    }

    private static String cadena(JsonNode j, String nombre) {
        JsonNode v = j.get(nombre);
        return v != null && v.isTextual() && !v.asText().isBlank() ? v.asText() : null;
    }

    public static ErrorApi sinConexion() { return new ErrorApi(ErrorApi.Tipo.SIN_CONEXION, 0, MSJ_SIN_CONEXION, null, null); }
    public static ErrorApi tiempoAgotado() { return new ErrorApi(ErrorApi.Tipo.TIEMPO_AGOTADO, 0, MSJ_TIEMPO, null, null); }
}
