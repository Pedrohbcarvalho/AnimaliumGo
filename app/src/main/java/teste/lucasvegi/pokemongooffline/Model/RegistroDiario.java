package teste.lucasvegi.pokemongooffline.Model;

import com.google.gson.annotations.SerializedName;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

// Um registro do Diário com o ponto, a data e a origem (GET /api/capturas/me/registros).
// Usado pelo Mapa do Diário: cada registro vira um marcador no mapa.
public class RegistroDiario {

    // Mesmo formato do toISOString do JavaScript usado em Evento (UTC com milissegundos)
    private static final String FORMATO_ISO = "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'";

    public static final String ORIGEM_OVO = "ovo";
    public static final String ORIGEM_TROCA = "troca";

    @SerializedName("idAnimal")
    private int idAnimal;

    @SerializedName("latitude")
    private double latitude;

    @SerializedName("longitude")
    private double longitude;

    @SerializedName("dtCaptura")
    private String dtCaptura; // ISO 8601

    // "catalogacao", "ovo" ou "troca"
    @SerializedName("origem")
    private String origem;

    // Só nome, nome científico, foto e id (o servidor não manda o resto da espécie)
    @SerializedName("animal")
    private Animal animal;

    public int getIdAnimal() { return idAnimal; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public String getDtCaptura() { return dtCaptura; }
    public String getOrigem() { return origem; }
    public Animal getAnimal() { return animal; }

    // 0,0 = registro feito sem posição do GPS: não dá para mostrar no mapa
    public boolean temPosicao() {
        return !(latitude == 0 && longitude == 0);
    }

    // "dd/MM/yyyy" no fuso do aparelho. Vazio se a data vier em formato inesperado.
    public String getDataFormatada() {
        if (dtCaptura == null) return "";
        try {
            SimpleDateFormat iso = new SimpleDateFormat(FORMATO_ISO, Locale.US);
            iso.setTimeZone(TimeZone.getTimeZone("UTC"));
            Date data = iso.parse(dtCaptura);
            return new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(data);
        } catch (ParseException e) {
            return "";
        }
    }

    // Texto do balão do marcador, conforme a forma como a espécie entrou no Diário
    public String getDescricaoOrigem() {
        String data = getDataFormatada();
        String quando = data.isEmpty() ? "" : " em " + data;
        if (ORIGEM_OVO.equals(origem)) return "Chocado de um ovo" + quando;
        if (ORIGEM_TROCA.equals(origem)) return "Recebido por troca" + quando;
        return "Catalogado" + quando;
    }
}
