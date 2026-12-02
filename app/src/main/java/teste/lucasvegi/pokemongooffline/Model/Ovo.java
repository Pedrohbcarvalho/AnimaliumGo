package teste.lucasvegi.pokemongooffline.Model;

import com.google.gson.annotations.SerializedName;

// Ovo do jogador, como vem do servidor (GET /api/ovos/me e POST /api/ovos/caminhada).
// Todos os ovos são iguais: a cor só escolhe o desenho. A espécie é sorteada pelo servidor
// quando o ovo choca, então não existe aqui.
public class Ovo {

    @SerializedName("idOvo")
    private int idOvo;

    // "verde", "laranja", "azul" ou "vermelho"
    @SerializedName("cor")
    private String cor;

    @SerializedName("incubado")
    private boolean incubado;

    @SerializedName("kmAndado")
    private double kmAndado;

    @SerializedName("chocado")
    private boolean chocado;

    public int getIdOvo() { return idOvo; }
    public String getCor() { return cor != null ? cor : "verde"; }
    public boolean isIncubado() { return incubado; }
    public double getKmAndado() { return kmAndado; }
    public boolean isChocado() { return chocado; }

    public void setIncubado(boolean incubado) { this.incubado = incubado; }
}
