package teste.lucasvegi.pokemongooffline.Model;

import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.List;

// Resposta de GET /api/ovos/me e POST /api/ovos/caminhada.
// "chocados" e "progresso" só vêm na caminhada, quando algum ovo chocou.
public class RespostaOvos {

    @SerializedName("ovos")
    private List<Ovo> ovos;

    @SerializedName("kmParaChocar")
    private double kmParaChocar;

    // Espécies que acabaram de chocar (já registradas no Diário pelo servidor)
    @SerializedName("chocados")
    private List<Animal> chocados;

    @SerializedName("progresso")
    private Progresso progresso;

    public List<Ovo> getOvos() { return ovos != null ? ovos : new ArrayList<Ovo>(); }
    public double getKmParaChocar() { return kmParaChocar; }
    public List<Animal> getChocados() { return chocados != null ? chocados : new ArrayList<Animal>(); }
    public Progresso getProgresso() { return progresso; }

    public static class Progresso {
        @SerializedName("xp")
        private int xp;

        @SerializedName("nivel")
        private int nivel;

        public int getXp() { return xp; }
        public int getNivel() { return nivel; }
    }
}
