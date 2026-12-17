package labd2m.ufv.animaliumgo.Model;

import android.database.Cursor;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import labd2m.ufv.animaliumgo.Util.BancoDadosSingleton;

// DESACOPLADO (2026-11): doces/evolução não são mais usados; mantido só como referência.
public class Doce implements Serializable{
    private int idDoce;
    private String nomeEspecie;
    private int quantidade;

    public Doce(){

    }

    public int getIdDoce() {
        return idDoce;
    }

    public void setIdDoce(int idDoce) {
        this.idDoce = idDoce;
    }

    public String getNomeEspecie() {
        return nomeEspecie;
    }

    public void setNomeEspecie(String nomeEspecie) {
        this.nomeEspecie = nomeEspecie;
    }

    public int getQuantidade() {
        return quantidade;
    }

    public void setQuantidade(int quantidade) {
        this.quantidade = quantidade;
    }

    protected Doce(int idDoce, String nomeEspecie, int quantidade){
        this.idDoce = idDoce;
        this.nomeEspecie = nomeEspecie;
        this.quantidade = quantidade;
    }
}
