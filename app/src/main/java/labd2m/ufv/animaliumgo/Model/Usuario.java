package labd2m.ufv.animaliumgo.Model;

import android.content.ContentValues;
import android.database.Cursor;
import android.location.Location;
import android.util.Log;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import labd2m.ufv.animaliumgo.Util.BancoDadosSingleton;
import labd2m.ufv.animaliumgo.Util.MyApp;
import labd2m.ufv.animaliumgo.Util.TimeUtil;

/**
 * Created by Lucas on 08/12/2016.
 */
public class Usuario {
    private String login; // e-mail do usuário (a senha nunca é guardada no aparelho)
    private String nome;
    private String sexo;
    private String foto;
    private String dtCadastro;
    private Map<Especie,List<EspecieCapturada>> especies;
    private int nivel;
    private int xp;

    public Usuario(){

    }

    protected Usuario(String lg) {
        this.login = lg;
        especies = new HashMap<Especie, List<EspecieCapturada>>();

        preencherCapturas();
    }

    public String getLogin() {
        return login;
    }

    public void setLogin(String login) {
        this.login = login;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getSexo() {
        return sexo;
    }

    public void setSexo(String sexo) {
        this.sexo = sexo;
    }

    public String getFoto() {
        return foto;
    }

    public void setFoto(String foto) {
        this.foto = foto;
    }

    public String getDtCadastro() {
        return dtCadastro;
    }

    public void setDtCadastro(String dtCadastro) {
        this.dtCadastro = dtCadastro;
    }

    public Map<Especie, List<EspecieCapturada>> getEspecies() {
        return especies;
    }

    public int getNivel() {
        return nivel;
    }

    public void setNivel(int nivel) {
        this.nivel = nivel;
    }

    public int getXp() {
        return xp;
    }

    public void setXp(int xp) {
        this.xp = xp;
    }

    private void preencherCapturas(){
        //TODO: verificar se é necessário sincronizar com o server antes dessa operação. Nova operação da controladora será necessária para isso!

        try {
            Log.i("DAO_USER", "Preenchendo capturas...");

            //Select p.idEspecie idEspecie, pu.latitude latitude, pu.longitude longitude, pu.dtCaptura dtCaptura from especie p, usuario u, especieusuario pu where p.idEspecie = pu.idEspecie and u.login = pu.login and u.login = login
            Cursor cEsp = BancoDadosSingleton.getInstance().buscar("especie p, usuario u, especieusuario pu",
                    new String[]{"p.idEspecie idEspecie", "pu.latitude latitude", "pu.longitude longitude", "pu.dtCaptura dtCaptura", "pu.estaBloqueado estaBloqueado"},
                    "p.idEspecie = pu.idEspecie and u.login = pu.login and u.login = ?",
                    new String[]{this.login},
                    "p.idEspecie asc");

            //obtem lista de especies da controladora geral
            List<Especie> listaEsp = ControladoraFachadaSingleton.getInstance().getEspecies();

            while (cEsp.moveToNext()) {

                int idEsp = cEsp.getColumnIndex("idEspecie");
                int lat = cEsp.getColumnIndex("latitude");
                int longi = cEsp.getColumnIndex("longitude");
                int dtCaptura = cEsp.getColumnIndex("dtCaptura");
                int estaBloqueado = cEsp.getColumnIndex("estaBloqueado");

                //procura o especie retornado do banco na lista de especies da controladora geral
                for (Especie especie : listaEsp) {
                    if (especie.getNumero() == cEsp.getInt(idEsp)) {

                        //cria objeto EspecieCapturada com informações vindas do banco
                        EspecieCapturada pc = new EspecieCapturada();
                        pc.setLatitude(cEsp.getDouble(lat));
                        pc.setLongitude(cEsp.getDouble(longi));
                        pc.setDtCaptura(cEsp.getString(dtCaptura));
                        pc.setEstaBloqueado(cEsp.getInt(estaBloqueado));

                        //verifica se lista de algum especie ainda não existe
                        if(especies.get(especie) == null) {
                            especies.put(especie, new ArrayList<EspecieCapturada>());
                            Log.i("DAO_USER", "Preenchendo captura nova");
                        }else{
                            Log.i("DAO_USER", "Preenchendo captura conhecida");
                        }

                        //adiciona o especie na lista da sua categoria
                        especies.get(especie).add(pc);
                    }
                }
            }
            cEsp.close();
        }catch (Exception e){
            Log.e("DAO_USER", "ERRO: " + e.getMessage());
        }

    }

    // DESACOPLADO (2026-11): doces/evolução não são mais usados; mantido só como referência.
    public void somarDoces(Especie p, int num){
        // 1. Busca o doce filtrando pelo ID e pelo LOGIN do utilizador
        Cursor cDoce = BancoDadosSingleton.getInstance().buscar("doce",
                new String[]{"idDoce","nome","quant"},
                "idDoce = ? AND loginUsuario = ?",
                new String[]{String.valueOf(p.getIdDoce()), this.login}, "");

        if (cDoce.moveToNext()) {
            int idD = cDoce.getColumnIndex("idDoce");
            int nome = cDoce.getColumnIndex("nome");
            int quantDoces = cDoce.getColumnIndex("quant");

            ContentValues valoresDoce = new ContentValues();
            valoresDoce.put("idDoce", cDoce.getInt(idD));
            valoresDoce.put("nome", cDoce.getString(nome));
            valoresDoce.put("quant", cDoce.getInt(quantDoces) + num);

            // 2. Atualiza apenas o registo deste utilizador específico
            BancoDadosSingleton.getInstance().atualizar("doce", valoresDoce,
                    "idDoce = ? AND loginUsuario = ?",
                    new String[]{String.valueOf(p.getIdDoce()), this.login});

            Log.i("DOCES", "Quantidade de doces do " + cDoce.getString(nome)+ " = " + (int)(cDoce.getInt(quantDoces)+num) );
        }
        cDoce.close();
    }

    public boolean capturar(Aparecimento aparecimento){
        try {
            Log.i("CAPTURA", "Capturando " + aparecimento.getEspecie().getNome());

            //TODO: RESOLVIDO - procura na lista de especies da controladora o especie capturado.
            //Especie espAux = ControladoraFachadaSingleton.getInstance().convertEspecieSerializableToObject(aparecimento.getEspecie());
            Especie espAux = aparecimento.getEspecie();

            //Obtem timeStamp da captura
            Map<String, String> ts = TimeUtil.getHoraMinutoSegundoDiaMesAno();
            String dtCap = ts.get("dia") + "/" + ts.get("mes") + "/" + ts.get("ano") + " " + ts.get("hora") + ":" + ts.get("minuto") + ":" + ts.get("segundo");

            //Prepara valores para serem persistidos no banco
            ContentValues valores = new ContentValues();
            valores.put("login", this.login);
            valores.put("idEspecie", espAux.getNumero());
            valores.put("dtCaptura", dtCap);
            valores.put("latitude", aparecimento.getLatitude());
            valores.put("longitude", aparecimento.getLongitude());
            valores.put("estaBloqueado",0);

            //Persiste captura no banco
            BancoDadosSingleton.getInstance().inserir("especieusuario", valores);

            //(doces desacoplados em 2026-11: a captura não soma mais doces)

            //cria objeto EspecieCapturada com informações vindas do objeto Aparecimento parâmetro
            EspecieCapturada pc = new EspecieCapturada();
            pc.setLatitude(aparecimento.getLatitude());
            pc.setLongitude(aparecimento.getLongitude());
            pc.setDtCaptura(dtCap);

            //verifica se lista de algum especie ainda não existe
            if(especies.get(espAux) == null) {
                especies.put(espAux, new ArrayList<EspecieCapturada>());
                Log.d("CAPTURA", "Especie novo");
            }else{
                Log.d("CAPTURA", "Especie conhecido");
            }

            //adiciona o especie na lista da sua especie
            especies.get(espAux).add(pc);

            //TODO: subir a captura para o servidor web

            return true;

        }catch (Exception e){
            Log.e("CAPTURA", "ERRO: " + e.getMessage());
            return false;
        }
    }

    public int getQuantidadeCapturas(Especie esp, boolean pegarTrocados){
        if(pegarTrocados) {
            if (especies.containsKey(esp)) {
                return especies.get(esp).size();
            }
        } else {
            if(esp == null) return 0;
            int ans = 0;
            if (especies.containsKey(esp)) {
                for (EspecieCapturada capt: especies.get(esp)) {
                    if (capt.getEstaBloqueado() == 0)
                        ans++;
                }
                return ans;
            }
        }
        return 0;
    }

    public int getQuantidadeCapturas(Especie esp){
        return getQuantidadeCapturas(esp, true);
    }

}
