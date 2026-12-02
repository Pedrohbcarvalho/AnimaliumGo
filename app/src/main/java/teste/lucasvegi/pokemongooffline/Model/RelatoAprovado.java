package teste.lucasvegi.pokemongooffline.Model;

import com.google.gson.annotations.SerializedName;

// Relato VGI aprovado, como vem de GET /api/vgi/aprovados: só o necessário para o sorteio
// local (sem foto e sem autor). O idReport aparece nos logs do sorteio.
public class RelatoAprovado {

    @SerializedName("idReport")
    private int idReport;

    @SerializedName("idAnimalSugerido")
    private int idAnimalSugerido;

    @SerializedName("latitude")
    private double latitude;

    @SerializedName("longitude")
    private double longitude;

    public int getIdReport() { return idReport; }
    public int getIdAnimalSugerido() { return idAnimalSugerido; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
}
