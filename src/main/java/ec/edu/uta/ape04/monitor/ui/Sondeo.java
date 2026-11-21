package ec.edu.uta.ape04.monitor.ui;

import ec.edu.uta.ape04.monitor.api.ClienteApi;
import ec.edu.uta.ape04.monitor.api.ErrorApi;
import ec.edu.uta.ape04.monitor.logica.Retroceso;
import ec.edu.uta.ape04.monitor.modelo.Notificacion;
import javafx.animation.PauseTransition;
import javafx.concurrent.Task;
import javafx.util.Duration;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.LongSupplier;

/**
 * Servicio de sondeo (equivalente a ScheduledService): una sola petición a la vez en un hilo
 * de fondo, resultados entregados en el hilo de JavaFX y la siguiente programada al terminar,
 * de modo que nunca se solapan peticiones ni se bloquea la interfaz.
 * - Primera carga: GET ?limit=50. Siguientes: GET ?desdeId={maxId}&limit=100.
 * - Éxito: siguiente en el intervalo (4 s por defecto). Fallo recuperable: retroceso 4, 8, 16, 30 s.
 * - 401: se detiene y avisa (sesión vencida).
 */
public class Sondeo {
    public interface Oyente {
        void alIniciar(String ruta);
        void alRecibir(ClienteApi.Respuesta<List<Notificacion>> r, boolean primeraCarga);
        void alFallar(ErrorApi e, String ruta, int intento, int proximoEnS);
        void alSesionVencida(ErrorApi e, String ruta);
    }

    private final ClienteApi api;
    private final int intervaloS;
    private final LongSupplier maxId;
    private final Oyente oyente;
    private final ExecutorService hilo = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "sondeo-notificaciones");
        t.setDaemon(true);
        return t;
    });

    private PauseTransition espera;
    private Task<?> enCurso;
    private boolean pausado, detenido, primeraHecha;
    private int intentos;
    private Instant proximo;

    public Sondeo(ClienteApi api, int intervaloS, LongSupplier maxId, Oyente oyente) {
        this.api = api; this.intervaloS = intervaloS; this.maxId = maxId; this.oyente = oyente;
    }

    /** Ejecuta una consulta ahora (F5, "Reintentar ahora" o reanudar). Ignorada si ya hay una en curso. */
    public void ahora() {
        if (detenido || enCurso != null) return;
        cancelarEspera();
        final boolean primera = !primeraHecha;
        final long desde = maxId.getAsLong();
        final String ruta = primera ? "/api/notificaciones?limit=50" : "/api/notificaciones?desdeId=" + desde + "&limit=100";
        Task<ClienteApi.Respuesta<List<Notificacion>>> t = new Task<>() {
            @Override protected ClienteApi.Respuesta<List<Notificacion>> call() throws Exception {
                return primera ? api.ultimas(50) : api.desde(desde, 100);
            }
        };
        enCurso = t;
        oyente.alIniciar(ruta);
        t.setOnSucceeded(e -> {
            enCurso = null;
            if (detenido) return;
            primeraHecha = true;
            intentos = 0;
            oyente.alRecibir(t.getValue(), primera);
            programar(intervaloS);
        });
        t.setOnFailed(e -> {
            enCurso = null;
            if (detenido) return;
            Throwable ex = t.getException();
            ErrorApi err = ex instanceof ErrorApi ea ? ea : new ErrorApi(ErrorApi.Tipo.DESCONOCIDO, 0, String.valueOf(ex.getMessage()), null, null);
            if (err.tipo() == ErrorApi.Tipo.NO_AUTENTICADO) {
                pausado = true;
                proximo = null;
                oyente.alSesionVencida(err, ruta);
                return;
            }
            intentos++;
            int s = Retroceso.segundos(intentos, intervaloS);
            oyente.alFallar(err, ruta, intentos, s);
            programar(s);
        });
        hilo.submit(t);
    }

    private void programar(int segundos) {
        cancelarEspera();
        if (pausado || detenido) { proximo = null; return; }
        proximo = Instant.now().plusSeconds(segundos);
        espera = new PauseTransition(Duration.seconds(segundos));
        espera.setOnFinished(e -> ahora());
        espera.play();
    }

    private void cancelarEspera() {
        if (espera != null) { espera.stop(); espera = null; }
    }

    public void pausar() { pausado = true; cancelarEspera(); proximo = null; }

    public void reanudar() { pausado = false; intentos = 0; ahora(); }

    public void detener() {
        detenido = true;
        cancelarEspera();
        if (enCurso != null) enCurso.cancel();
        hilo.shutdownNow();
    }

    public boolean pausado() { return pausado; }
    public boolean ocupado() { return enCurso != null; }
    public int intentos() { return intentos; }
    public int intervaloS() { return intervaloS; }
    /** Momento del próximo sondeo, o null si está en pausa o hay una petición en curso. */
    public Instant proximo() { return proximo; }
}
