package teste.lucasvegi.pokemongooffline.Util;

import android.content.Context;
import android.content.SharedPreferences;
import android.location.Location;
import android.util.Log;

// Distância caminhada para chocar os ovos, somada NO APARELHO a cada atualização do GPS.
// Nada é enviado enquanto o jogador anda: o total pendente vai para o servidor numa única
// requisição quando ele abre a tela de ovos (POST /api/ovos/caminhada), que decide a eclosão.
// O total fica em SharedPreferences, então sobrevive a fechar o app. Logs: tag CAMINHADA.
//
// Antitrapaça simples: um trecho entre dois pontos do GPS é IGNORADO quando
//  - tem menos de DISTANCIA_MINIMA_M (ruído do GPS com o celular parado);
//  - a velocidade passa de VELOCIDADE_MAXIMA_KMH (carro/ônibus, salto de sinal ou GPS falso);
//  - a posição vem de um app de GPS falso (isFromMockProvider).
// Não é à prova de tudo: quem altera o próprio app pode enviar qualquer valor, e o servidor
// só recusa envios absurdos.
public final class CaminhadaOvos {

    private static final String TAG = "CAMINHADA";
    private static final String PREF_NAME = "CaminhadaOvos";
    private static final String KEY_KM_PENDENTES = "km_pendentes";
    private static final String KEY_TEM_INCUBADO = "tem_ovo_incubado";

    static final double DISTANCIA_MINIMA_M = 5;
    static final double VELOCIDADE_MAXIMA_KMH = 15;

    // Último ponto aceito como referência (só em memória: ao reabrir o app, recomeça daqui)
    private static Location ultimoPonto;

    private CaminhadaOvos() {
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    // Chamado a cada atualização do GPS pelo mapa
    public static synchronized void registrar(Context ctx, Location atual) {
        if (atual == null) return;

        if (atual.isFromMockProvider()) {
            Log.w(TAG, "Posição de GPS falso ignorada");
            ultimoPonto = null;
            return;
        }

        // Só conta enquanto houver ovo incubado (segundo a última lista vinda do servidor)
        if (!prefs(ctx).getBoolean(KEY_TEM_INCUBADO, false)) {
            ultimoPonto = atual;
            return;
        }

        if (ultimoPonto == null) {
            ultimoPonto = atual;
            return;
        }

        double metros = ultimoPonto.distanceTo(atual);
        if (metros < DISTANCIA_MINIMA_M) return; // ruído: mantém a referência para acumular

        double horas = (atual.getTime() - ultimoPonto.getTime()) / 3600000.0;
        double kmh = horas > 0 ? (metros / 1000.0) / horas : Double.MAX_VALUE;
        ultimoPonto = atual;

        if (kmh > VELOCIDADE_MAXIMA_KMH) {
            Log.w(TAG, String.format(java.util.Locale.US,
                    "Trecho de %.0f m ignorado: %.1f km/h acima do limite de caminhada", metros, kmh));
            return;
        }

        double total = getKmPendentes(ctx) + metros / 1000.0;
        prefs(ctx).edit().putFloat(KEY_KM_PENDENTES, (float) total).apply();
        Log.d(TAG, String.format(java.util.Locale.US, "+%.0f m (%.1f km/h) | pendente: %.3f km", metros, kmh, total));
    }

    public static double getKmPendentes(Context ctx) {
        return prefs(ctx).getFloat(KEY_KM_PENDENTES, 0f);
    }

    // Tira só o que foi enviado: o que for andado durante a requisição continua pendente
    public static synchronized void descontar(Context ctx, double kmEnviados) {
        double resto = Math.max(0, getKmPendentes(ctx) - kmEnviados);
        prefs(ctx).edit().putFloat(KEY_KM_PENDENTES, (float) resto).apply();
    }

    public static void setTemOvoIncubado(Context ctx, boolean temIncubado) {
        prefs(ctx).edit().putBoolean(KEY_TEM_INCUBADO, temIncubado).apply();
        if (!temIncubado) ultimoPonto = null;
    }

    // Logout: a distância pendente pertence ao jogador que saiu
    public static synchronized void limpar(Context ctx) {
        prefs(ctx).edit().clear().apply();
        ultimoPonto = null;
    }
}
