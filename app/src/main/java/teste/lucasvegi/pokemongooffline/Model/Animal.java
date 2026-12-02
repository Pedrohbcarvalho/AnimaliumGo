package teste.lucasvegi.pokemongooffline.Model;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;
import java.util.List;

public class Animal implements Serializable {

    @SerializedName("idAnimal")
    private int id;

    // Id do animal do qual este evolui (null se for forma base)
    @SerializedName("idAnimalBase")
    private Integer idAnimalBase;

    @SerializedName("nomePopular")
    private String nomePopular;

    @SerializedName("nomeCientifico")
    private String nomeCientifico;

    @SerializedName("classe")
    private String classeAnimal;

    @SerializedName("subordem")
    private String subordem;

    @SerializedName("familia")
    private String familia;

    @SerializedName("tamanhoMedio")
    private String tamanhoMedio;

    @SerializedName("pesoMedio")
    private String pesoMedio;

    @SerializedName("dieta")
    private String dieta;

    @SerializedName("habito")
    private String habito;

    @SerializedName("habitat")
    private String habitat;

    @SerializedName("statusIUCN")
    private String statusIUCN;

    @SerializedName("periculosidade")
    private String periculosidade;

    @SerializedName("foto")
    private String fotoUrl;

    // Zonas de habitat da espécie (GET /api/animais já envia). Usadas pelo sorteio local.
    @SerializedName("retangulos")
    private List<Evento.Retangulo> retangulos;

    public Animal() {
    }

    // Getters
    public int getId() { return id; }
    public String getNomePopular() { return nomePopular; }
    public String getNomeCientifico() { return nomeCientifico; }
    public String getClasseAnimal() { return classeAnimal; }
    public String getSubordem() { return subordem; }
    public String getFamilia() { return familia; }
    public String getTamanhoMedio() { return tamanhoMedio; }
    public String getPesoMedio() { return pesoMedio; }
    public String getDieta() { return dieta; }
    public String getHabito() { return habito; }
    public String getHabitat() { return habitat; }
    public String getStatusIUCN() { return statusIUCN; }
    public String getPericulosidade() { return periculosidade; }
    public String getFotoUrl() { return fotoUrl; }
    public Integer getIdAnimalBase() { return idAnimalBase; }
    public List<Evento.Retangulo> getRetangulos() {
        return retangulos != null ? retangulos : java.util.Collections.<Evento.Retangulo>emptyList();
    }


    public void setId(int id) { this.id = id; }
    public void setNomePopular(String nomePopular) { this.nomePopular = nomePopular; }
    public void setNomeCientifico(String nomeCientifico) { this.nomeCientifico = nomeCientifico; }
    public void setClasseAnimal(String classeAnimal) { this.classeAnimal = classeAnimal; }
    public void setSubordem(String subordem) { this.subordem = subordem; }
    public void setFamilia(String familia) { this.familia = familia; }
    public void setTamanhoMedio(String tamanhoMedio) { this.tamanhoMedio = tamanhoMedio; }
    public void setPesoMedio(String pesoMedio) { this.pesoMedio = pesoMedio; }
    public void setDieta(String dieta) { this.dieta = dieta; }
    public void setHabito(String habito) { this.habito = habito; }
    public void setHabitat(String habitat) { this.habitat = habitat; }
    public void setStatusIUCN(String statusIUCN) { this.statusIUCN = statusIUCN; }
    public void setPericulosidade(String periculosidade) { this.periculosidade = periculosidade; }
    public void setFotoUrl(String fotoUrl) { this.fotoUrl = fotoUrl; }
    public void setIdAnimalBase(Integer idAnimalBase) { this.idAnimalBase = idAnimalBase; }
}