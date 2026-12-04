package teste.lucasvegi.pokemongooffline.Util;

import android.util.Log;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStreamReader;
import java.io.Reader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

// Consulta o Open-Meteo (serviço gratuito, sem chave) para saber se está chovendo na posição do
// jogador. Usado pelo sorteio de aparições: chovendo, as espécies favorecidas pela chuva ganham
// mais tickets. Logs: tag CLIMA.
//
// - A posição vai arredondada para 2 casas (~1 km): basta para o clima e expõe menos o jogador.
// - O resultado é reaproveitado por 15 minutos (intervalo de atualização do próprio Open-Meteo)
//   enquanto o jogador continuar na mesma área.
// - Sem conexão ou com resposta inválida, considera que não está chovendo.
public final class ClimaAtual {

    private static final String TAG = "CLIMA";
    private static final long VALIDADE_MS = 15 * 60 * 1000L;
    private static final int TEMPO_LIMITE_MS = 5000;

    private static String areaGuardada;
    private static boolean chovendoGuardado;
    private static long consultadoEm;

    private ClimaAtual() {
    }

    // SÍNCRONO: rode fora da UI thread (é chamado pela thread de sorteio do MapActivity)
    public static synchronized boolean estaChovendo(double lat, double lng) {
        String area = String.format(Locale.US, "%.2f,%.2f", lat, lng);
        long agora = System.currentTimeMillis();
        if (area.equals(areaGuardada) && agora - consultadoEm < VALIDADE_MS) {
            return chovendoGuardado;
        }

        String[] partes = area.split(",");
        String url = "https://api.open-meteo.com/v1/forecast?latitude=" + partes[0]
                + "&longitude=" + partes[1] + "&current=precipitation";

        HttpURLConnection conexao = null;
        try {
            conexao = (HttpURLConnection) new URL(url).openConnection();
            conexao.setConnectTimeout(TEMPO_LIMITE_MS);
            conexao.setReadTimeout(TEMPO_LIMITE_MS);
            if (conexao.getResponseCode() != HttpURLConnection.HTTP_OK) {
                Log.w(TAG, "Open-Meteo respondeu HTTP " + conexao.getResponseCode() + ": considerando sem chuva");
                return false;
            }

            double precipitacao;
            try (Reader leitor = new InputStreamReader(conexao.getInputStream(), StandardCharsets.UTF_8)) {
                JsonObject resposta = new JsonParser().parse(leitor).getAsJsonObject();
                precipitacao = resposta.getAsJsonObject("current").get("precipitation").getAsDouble();
            }

            // Precipitação (mm) no último intervalo: qualquer valor acima de zero conta como chuva
            areaGuardada = area;
            chovendoGuardado = precipitacao > 0;
            consultadoEm = agora;
            Log.d(TAG, "Open-Meteo em " + area + ": precipitação " + precipitacao + " mm -> "
                    + (chovendoGuardado ? "chovendo" : "sem chuva"));
            return chovendoGuardado;
        } catch (Exception e) {
            // Sem conexão, tempo esgotado ou JSON inesperado: não guarda, tenta de novo no próximo sorteio
            Log.w(TAG, "Não foi possível consultar o Open-Meteo (" + e.getMessage() + "): considerando sem chuva");
            return false;
        } finally {
            if (conexao != null) conexao.disconnect();
        }
    }
}
