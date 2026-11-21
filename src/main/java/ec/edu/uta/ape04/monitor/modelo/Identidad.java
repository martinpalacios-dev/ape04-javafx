package ec.edu.uta.ape04.monitor.modelo;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

/** Respuesta de GET /api/identidad: {usuario, roles:["ROLE_X"]}. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Identidad(String usuario, List<String> roles) {
    /** Rol principal sin el prefijo ROLE_ (por ejemplo CONSULTA). */
    public String rol() {
        if (roles == null || roles.isEmpty()) return "SIN ROL";
        String r = roles.get(0);
        return r.startsWith("ROLE_") ? r.substring(5) : r;
    }
}
