package teste.lucasvegi.pokemongooffline.Model;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;
import java.util.List;

// Classe de dados pura: espelha o JSON de GET /api/eventos
public class Evento implements Serializable {

    // A API manda as datas no formato do toISOString do JavaScript, sempre em UTC e com
    // milissegundos (ex.: 2026-12-01T14:00:00.000Z). java.time só existe a partir do
    // Android 8 (minSdk do app é 24), por isso o SimpleDateFormat com fuso fixo em UTC.
    private static final String FORMATO_ISO = "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'";

    @SerializedName("idEvento")
    private int idEvento;

    @SerializedName("nome")
    private String nome;

    @SerializedName("dataInicio")
    private String dataInicio; // ISO 8601

    @SerializedName("dataFim")
    private String dataFim; // ISO 8601

    @SerializedName("animais")
    private List<EventoAnimal> animais;

    @SerializedName("retangulos")
    private List<Retangulo> retangulos;

    public Evento() {
    }

    public int getIdEvento() { return idEvento; }
    public String getNome() { return nome; }
    public String getDataInicio() { return dataInicio; }
    public String getDataFim() { return dataFim; }
    public List<EventoAnimal> getAnimais() { return animais; }
    public List<Retangulo> getRetangulos() {
        return retangulos != null ? retangulos : java.util.Collections.<Retangulo>emptyList();
    }

    // Início e fim em milissegundos (UTC). -1 se a data vier vazia ou em formato inesperado.
    public long getInicioMs() { return paraMs(dataInicio); }
    public long getFimMs() { return paraMs(dataFim); }

    private static long paraMs(String iso) {
        if (iso == null) return -1;
        try {
            java.text.SimpleDateFormat f = new java.text.SimpleDateFormat(FORMATO_ISO, java.util.Locale.US);
            f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
            return f.parse(iso).getTime();
        } catch (java.text.ParseException e) {
            return -1;
        }
    }

    public static class EventoAnimal implements Serializable {
        @SerializedName("idAnimal")
        private int idAnimal;

        @SerializedName("taxaAparicao")
        private double taxaAparicao;

        @SerializedName("animal")
        private Animal animal;

        public int getIdAnimal() { return idAnimal; }
        public double getTaxaAparicao() { return taxaAparicao; }
        public Animal getAnimal() { return animal; }
    }

    public static class Retangulo implements Serializable {
        @SerializedName("lat_sw")
        private double latSw;

        @SerializedName("lng_sw")
        private double lngSw;

        @SerializedName("lat_ne")
        private double latNe;

        @SerializedName("lng_ne")
        private double lngNe;

        public double getLatSw() { return latSw; }
        public double getLngSw() { return lngSw; }
        public double getLatNe() { return latNe; }
        public double getLngNe() { return lngNe; }
    }
}
