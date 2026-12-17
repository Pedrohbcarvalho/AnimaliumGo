package labd2m.ufv.animaliumgo.Model;

import android.content.ContentValues;
import android.database.Cursor;
import android.util.Log;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.ListIterator;
import java.util.Random;

import labd2m.ufv.animaliumgo.Util.BancoDadosSingleton;

/**
 * Created by Lucas on 02/12/2016.
 */
public class Especie implements Serializable{
    private int numero;
    private String nome;
    private String categoria;
    private int foto;
    private int icone;
    private List<Tipo> tipos;
    private int idDoce;
    private int idEspecieBase;
    Especie evolucao;

    public Especie(){

    }

    protected Especie(int numero, String nome, String categoria, int foto, int icone, int idDoce, int idEspecieBase, ControladoraFachadaSingleton cg){
        this.numero = numero;
        this.nome = nome;
        this.categoria = categoria;
        this.foto = foto;
        this.icone = icone;
        this.tipos = new ArrayList<Tipo>();
        this.idDoce = idDoce;
        this.idEspecieBase = idEspecieBase;

        preencherTipos(cg);
    }

    private void preencherTipos(ControladoraFachadaSingleton cg){
        //Select t.idTipo idTipo from especie p, tipo t, especietipo pt where p.idEspecie = pt.idEspecie and t.idTipo = pt.idTipo and p.idEspecie = numero
        Cursor cTipo = BancoDadosSingleton.getInstance().buscar("especie p, tipo t, especietipo pt",
                new String[]{"t.idTipo idTipo"},
                "p.idEspecie = pt.idEspecie AND t.idTipo = pt.idTipo AND p.idEspecie = " + this.numero,
                "");

        while (cTipo.moveToNext()){
            int idT = cTipo.getColumnIndex("idTipo");

            //procura o tipo retornado do banco na lista de tipos da controladora geral
            for(Tipo t : cg.getTipos()){
                if(t.getIdTipo() == cTipo.getInt(idT)){
                    this.tipos.add(t);
                }
            }
        }
        cTipo.close();
    }

    public List<Tipo> getTipos() {
        return tipos;
    }

    public int getNumero() {
        return numero;
    }

    public void setNumero(int numero) {
        this.numero = numero;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getCategoria() {
        return categoria;
    }

    public void setCategoria(String categoria) {
        this.categoria = categoria;
    }

    public int getFoto() {
        return foto;
    }

    public void setFoto(int foto) {
        this.foto = foto;
    }

    public int getIcone() {
        return icone;
    }

    public void setIcone(int icone) {
        this.icone = icone;
    }

    public int getIdDoce(){return idDoce;}

    public int getIdEspecieBase(){return idEspecieBase;}

    // DESACOPLADO (2026-11): doces/evolução não são mais usados; mantido só como referência.
    public Especie getEvolucao() {
        Cursor cEsp = BancoDadosSingleton.getInstance().buscar("especie p, especie pe",
                new String[]{"pe.idEspecie idEspecie", "pe.nome nome", "pe.categoria categoria", "pe.foto foto", "pe.icone icone",
                        "pe.idDoce idDoce", "pe.idEspecieBase idEspecieBase"},
                "pe.idEspecieBase = p.idEspecie AND pe.idEspecieBase = " + this.numero, "");

        //Se a busca não encontrar nada, já retorna null
        if(!cEsp.moveToNext()) {
            cEsp.close();
            return null;
        }

        //Caso especial: Eevee (possui 3 evoluções diretas)
        if(this.nome.equals("Eevee")) {
            Random evolEeve = new Random();
            int n = evolEeve.nextInt(3);
            Log.i("EVOLUCAO EEVVEE", "n = " + n);
            while (n>0){
                cEsp.moveToNext();
                n--;
            }
        }

        int numero = cEsp.getColumnIndex("idEspecie");
        int nome = cEsp.getColumnIndex("nome");
        int categoria = cEsp.getColumnIndex("categoria");
        int foto = cEsp.getColumnIndex("foto");
        int icone = cEsp.getColumnIndex("icone");
        int idDoce = cEsp.getColumnIndex("idDoce");
        int idEspecieBase = cEsp.getColumnIndex("idEspecieBase");

        evolucao = new Especie(cEsp.getInt(numero),cEsp.getString(nome),cEsp.getString(categoria),
                cEsp.getInt(foto),cEsp.getInt(icone),cEsp.getInt(idDoce), cEsp.getInt(idEspecieBase),
                ControladoraFachadaSingleton.getInstance());

        cEsp.close();

        return evolucao;
    }

    // DESACOPLADO (2026-11): usado só pela evolução, que não é mais usada.
    public boolean estaDisponivel(boolean atualizarFlagBloqueado){
        // SELECT pu.login login, pu.idEspecie idEspecie, pu.latitude latitude,pu.longitude longitude,pu.dtCaptura dtCaptura
        // FROM especie p, especieusuario pu
        // WHERE pu.estaBloqueado = 0 AND p.idEspecie = pu.idEspecie AND pu.idEspecie = this.numero
        Cursor c = BancoDadosSingleton.getInstance().buscar("especie p, especieusuario pu",
                new String[]{"pu.login login", "pu.idEspecie idEspecie", "pu.latitude latitude",
                        "pu.longitude longitude","pu.dtCaptura dtCaptura" },
                "pu.estaBloqueado = 0 AND p.idEspecie = pu.idEspecie AND pu.idEspecie = " + this.numero, "");

        //Se a busca não encontrar nada, retorna false
        if(!c.moveToNext()){
            c.close();
            return false;
        }

        // Atualizando a flag estaBloqueado para true
        if(atualizarFlagBloqueado) {
            int login = c.getColumnIndex("login");
            int idEspecie = c.getColumnIndex("idEspecie");
            int latitude = c.getColumnIndex("latitude");
            int longitude = c.getColumnIndex("longitude");
            int dtCaptura = c.getColumnIndex("dtCaptura");

            //Prepara valores para serem persistidos no banco
            ContentValues valores = new ContentValues();
            valores.put("login", c.getString(login));
            valores.put("idEspecie", c.getInt(idEspecie));
            valores.put("latitude", c.getDouble(latitude));
            valores.put("longitude", c.getDouble(longitude));
            valores.put("dtCaptura", c.getString(dtCaptura));
            valores.put("estaBloqueado", 1);

            //Atualiza o banco
            BancoDadosSingleton.getInstance().atualizar("especieusuario",valores,"login = '" + c.getString(login) +
                    "' AND idEspecie = '" + c.getInt(idEspecie) + "' AND dtCaptura = '" + c.getString(dtCaptura) + "'");
        }

        c.close();
        return true;
    }

    public int getQuantDocesNecessarios() {
        switch (this.categoria) {
            case "C":
                return 25;
            case "I":
                return 50;
            case "R":
                return 75;
            default:
                return 100;
        }
    }

    public int getQuantDocesObtidos(){
        Cursor cDoce = BancoDadosSingleton.getInstance().buscar("especie p, doce d",
                new String[]{"d.quant quant"},
                "p.idDoce = d.idDoce and d.idDoce = '" + this.getIdDoce() + "'",null);

        int quant = 0;
        if (cDoce.moveToNext()) {
            quant = cDoce.getInt(cDoce.getColumnIndex("quant"));
        }

        cDoce.close();

        return quant;

        /*
        Cursor cDoce = BancoDadosSingleton.getInstance().buscar("especie p, doce d",
                new String[]{"d.quant quant"},
                "p.idDoce = d.idDoce and d.idDoce = '" + this.getIdDoce() + "'",null);
        cDoce.moveToNext(); //obs: fora do while pois deve haver apenas uma linha de resposta

        return cDoce.getInt(cDoce.getColumnIndex("quant")); */
    }

    @Override
    public boolean equals(Object obj) {
        try {
            //Verificando se o segundo participante está nulo
            if (obj == null)
                return false;

            //verifica se são da mesma classe
            if (this.getClass() != obj.getClass())
                return false;

            //verifica se ocupam o mesmo lugar na memória
            if (super.equals(obj))
                return true;

            Especie esp = (Especie) obj;

            //Compara os dois objetos pelo estado interno
            if(this.getNumero() == esp.getNumero())
                return true;
            else
                return false;

        }catch (Exception e){
            return false;
        }
    }

    @Override
    public int hashCode() {
        //geração própria da hashCode para evitar colisão - objetos de classes diferentes com o mesmo hashCode
        //evita também que NÃO se retorne o mesmo hashCode para o mesmo objeto
        try {
            int numPrimo = 17;
            int hash = 1;

            //TÉCNICA: somar os hashCodes de todos os atributos da classe e multiplicar por um número primo
            hash = numPrimo * hash + ((this.nome == null) ? 0 : this.nome.hashCode());
            hash = numPrimo * hash + ((this.categoria == null) ? 0 : this.categoria.hashCode());
            hash = numPrimo * hash + (this.numero);
            hash = numPrimo * hash + (this.foto);
            hash = numPrimo * hash + (this.icone);
            hash = numPrimo * hash + (this.tipos.get(0).getIdTipo());
            hash = numPrimo * hash + ((this.tipos.get(0).getNome() == null) ? 0 : this.tipos.get(0).getNome().hashCode());
            if (this.tipos.size() > 1){
                hash = numPrimo * hash + (this.tipos.get(1).getIdTipo());
                hash = numPrimo * hash + ((this.tipos.get(1).getNome() == null) ? 0 : this.tipos.get(1).getNome().hashCode());
            }

            return hash;
        }catch (Exception e){
            return super.hashCode();
        }
    }
}
