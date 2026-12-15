package teste.lucasvegi.pokemongooffline.Model;

import android.Manifest;
import android.content.ContentValues;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.util.Log;
import android.widget.Toast;

import androidx.core.app.ActivityCompat;

import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.libraries.places.api.Places;
import com.google.android.libraries.places.api.model.PhotoMetadata;
import com.google.android.libraries.places.api.model.Place;
import com.google.android.libraries.places.api.net.FetchPhotoRequest;
import com.google.android.libraries.places.api.net.FetchPlaceRequest;
import com.google.android.libraries.places.api.net.PlacesClient;
import com.google.android.libraries.places.api.net.FindCurrentPlaceRequest;
import com.google.android.libraries.places.api.model.PlaceLikelihood;
import com.google.maps.model.PlacesSearchResult;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import teste.lucasvegi.pokemongooffline.Util.BancoDadosSingleton;
import teste.lucasvegi.pokemongooffline.Util.MyApp;
import teste.lucasvegi.pokemongooffline.Util.ClimaAtual;
import teste.lucasvegi.pokemongooffline.Util.NearbySearch;
import teste.lucasvegi.pokemongooffline.Util.RandomUtil;
import teste.lucasvegi.pokemongooffline.Util.TimeUtil;
import teste.lucasvegi.pokemongooffline.Util.TokenManager;

/**
 * Created by Lucas on 08/12/2016.
 */
public final class ControladoraFachadaSingleton {
    // Tempo de espera entre duas interações com o mesmo PokéStop (5 minutos)
    public static final long COOLDOWN_POKESTOP_MS = 5 * 60 * 1000L;

    private Usuario user;
    private Map<String,List<Pokemon>> pokemons;
    private Aparecimento[] aparecimentos = new Aparecimento[10];
    private List<Tipo> tiposPokemon;
    private static ControladoraFachadaSingleton INSTANCE = new ControladoraFachadaSingleton();
    private boolean sorteouLendario = false;
    // Últimos ovos conhecidos (vindos do servidor). Os ovos vivem no servidor; ver sincronizarOvos.
    private volatile List<Ovo> ovos = new ArrayList<>();
    private PerfilUsuario perfilUsuario; // perfil vindo da nuvem (GET /api/usuarios/me)

    // Espécies que o usuário já obteve (GET /api/capturas/me), idAnimal -> Animal. Decide o rótulo
    // "novo"/"conhecido" da captura e alimenta a busca do VGI (que funciona offline na mesma sessão).
    // Carregado logo DEPOIS do 1º sorteio (ver carregarCapturasSeNecessario) e
    // atualizado a cada captura/choco confirmado pelo servidor.
    private final Map<Integer, Animal> animaisCapturados = Collections.synchronizedMap(new LinkedHashMap<Integer, Animal>());
    private volatile boolean capturasCarregadas = false;


    // DESACOPLADO (2026-11): doces/evolução não são mais usados; mantido só como referência.
    private List<Doce> doces;

    private void daoDoce(){
        if (user == null) return;
        this.doces = new ArrayList<Doce>();

        Cursor c = BancoDadosSingleton.getInstance().buscar("doce",
                new String[]{"idDoce","nome","quant"},
                "loginUsuario = ?", new String[]{user.getLogin()}, "");

        while(c.moveToNext()){
            int idD = c.getColumnIndex("idDoce");
            int nome = c.getColumnIndex("nome");
            int quant = c.getColumnIndex("quant");

            Doce d = new Doce();
            d.setIdDoce(c.getInt(idD));
            d.setNomePkm(c.getString(nome));
            d.setQuantidade(c.getInt(quant));

            this.doces.add(d);
        }

        c.close();

        //TODO: apagar testes de impressão doce

        //IMPRIME DE TESTE
        for (Doce d : doces){
            Log.d("DOCES",d.getNomePkm() + ": " + d.getQuantidade());
        }
    }

    private ControladoraFachadaSingleton() {
        daoTipo();
        daoPokemons(this);
    }

    private void daoTipo(){
        this.tiposPokemon = new ArrayList<>();

        Cursor c = BancoDadosSingleton.getInstance().buscar("tipo",new String[]{"idTipo","nome"},"","");

        while(c.moveToNext()){
            int idT = c.getColumnIndex("idTipo");
            int name = c.getColumnIndex("nome");

            Tipo t = new Tipo();
            t.setIdTipo(c.getInt(idT));
            t.setNome(c.getString(name));

            this.tiposPokemon.add(t);
        }

        c.close();

        //TODO: apagar testes de impressão tipo

        //IMPRIME DE TESTE
        for (Tipo tp : tiposPokemon){
            Log.d("TIPOS",tp.getNome());
        }
    }

    private void daoPokemons(ControladoraFachadaSingleton controladorGeral){
        pokemons = new HashMap<String,List<Pokemon>>();

        Cursor c = BancoDadosSingleton.getInstance().buscar("pokemon",new String[]{"idPokemon","nome","categoria","foto","icone","idDoce","idPokemonBase"},"","");

        while(c.moveToNext()){
            int idP = c.getColumnIndex("idPokemon");
            int name = c.getColumnIndex("nome");
            int cat = c.getColumnIndex("categoria");
            int foto = c.getColumnIndex("foto");
            int icone = c.getColumnIndex("icone");
            int idDoce = c.getColumnIndex("idDoce");
            int idPokemonBase = c.getColumnIndex("idPokemonBase");

            Pokemon p = new Pokemon(c.getInt(idP),c.getString(name),c.getString(cat),c.getInt(foto),c.getInt(icone),c.getInt(idDoce), c.getInt(idPokemonBase),controladorGeral);

            //verifica se lista de alguma categoria ainda não existe
            if(pokemons.get(p.getCategoria()) == null)
                pokemons.put(p.getCategoria(),new ArrayList<Pokemon>());

            //adiciona o pokemon na lista da sua categoria
            pokemons.get(p.getCategoria()).add(p);
        }

        c.close();

        //TODO: apagar testes de impressão pokemon

        //IMPRIME POKEMONS COMUNS
        for(Pokemon pokemon : pokemons.get("C")){
            String tipos = "";
            for (Tipo tp :  pokemon.getTipos()){
                tipos += tp.getNome();
                tipos += "/";
            }
            Log.d("POKEMONS", pokemon.getNumero() + " - " + pokemon.getNome() + " - " + pokemon.getCategoria() + " - " + pokemon.getFoto() + " - " + pokemon.getIcone() + " - " + tipos);
        }

        //IMPRIME POKEMONS INCOMUNS
        for(Pokemon pokemon : pokemons.get("I")){
            String tipos = "";
            for (Tipo tp :  pokemon.getTipos()){
                tipos += tp.getNome();
                tipos += "/";
            }
            Log.d("POKEMONS", pokemon.getNumero() + " - " + pokemon.getNome() + " - " + pokemon.getCategoria() + " - " + pokemon.getFoto() + " - " + pokemon.getIcone() + " - " + tipos);
        }

        //IMPRIME POKEMONS RAROS
        for(Pokemon pokemon : pokemons.get("R")){
            String tipos = "";
            for (Tipo tp :  pokemon.getTipos()){
                tipos += tp.getNome();
                tipos += "/";
            }
            Log.d("POKEMONS", pokemon.getNumero() + " - " + pokemon.getNome() + " - " + pokemon.getCategoria() + " - " + pokemon.getFoto() + " - " + pokemon.getIcone() + " - " + tipos);
        }

        //IMPRIME POKEMONS LENDARIOS
        for(Pokemon pokemon : pokemons.get("L")){
            String tipos = "";
            for (Tipo tp :  pokemon.getTipos()){
                tipos += tp.getNome();
                tipos += "/";
            }
            Log.d("POKEMONS", pokemon.getNumero() + " - " + pokemon.getNome() + " - " + pokemon.getCategoria() + " - " + pokemon.getFoto() + " - " + pokemon.getIcone() + " - " + tipos);
        }
    }

    // Carrega para a memória APENAS o usuário informado (antes lia a tabela inteira e
    // o último registro "vencia", misturando usuários diferentes do mesmo aparelho).
    private boolean daoUsuario(String login){
        if (login == null) return false;

        Cursor c = BancoDadosSingleton.getInstance().buscar("usuario",
                new String[]{"login","nome","sexo","foto","dtCadastro","xp","nivel"},
                "login = ?", new String[]{login}, "");

        boolean achou = c.moveToFirst();
        if (achou) {
            Usuario u = new Usuario(c.getString(c.getColumnIndex("login")));
            u.setNome(c.getString(c.getColumnIndex("nome")));
            u.setSexo(c.getString(c.getColumnIndex("sexo")));
            u.setFoto(c.getString(c.getColumnIndex("foto")));
            u.setDtCadastro(c.getString(c.getColumnIndex("dtCadastro")));
            u.setXp(c.getInt(c.getColumnIndex("xp")));
            u.setNivel(c.getInt(c.getColumnIndex("nivel")));
            user = u;
        }
        c.close();

        return achou;
    }

    public static ControladoraFachadaSingleton getInstance(){
        return INSTANCE;
    }

    public Usuario getUsuario(){
        return this.user;
    }

    public PerfilUsuario getPerfilUsuario() {
        return perfilUsuario;
    }

    public void setPerfilUsuario(PerfilUsuario perfilUsuario) {
        this.perfilUsuario = perfilUsuario;
    }

    public InteracaoPokestop interagePokestop(Pokestop p, Date acesso){
        ContentValues valores = new ContentValues();

        valores.put("ultimoAcesso",acesso.getTime());

        Cursor cPokestop = BancoDadosSingleton.getInstance().buscar("interacaopokestop ip",
                new String[]{"ip.idPokestop idPokestop"},
                "ip.idPokestop = ? and ip.loginUsuario = ?",
                new String[]{p.getID(), user.getLogin()}, "");

        if(cPokestop.getCount() > 0){
            BancoDadosSingleton.getInstance().atualizar("interacaopokestop",
                    valores,
                    "idPokestop = ? and loginUsuario = ?",
                    new String[]{p.getID(), user.getLogin()});
        }
        else{
            valores.put("idPokestop",p.getID());
            valores.put("loginUsuario",user.getLogin());
            BancoDadosSingleton.getInstance().inserir("interacaopokestop",valores);
        }

        cPokestop.close();

        InteracaoPokestop interacaoPokestop = new InteracaoPokestop(p, user, acesso);
        p.setDisponivel(false);
        aumentaXp("pokestop");
        // O ovo é pedido ao servidor pela PokestopActivity (pegarOvo), que mostra o resultado
        return interacaoPokestop;
    }

    public InteracaoPokestop getUltimaInteracao(Pokestop p){
        Cursor cPokestop = BancoDadosSingleton.getInstance().buscar("interacaopokestop",
                new String[]{"ultimoAcesso"},
                "idPokestop = ? and loginUsuario = ?",
                new String[]{p.getID(), user.getLogin()}, "");

        Date access = null;
        while(cPokestop.getCount() > 0 && cPokestop.moveToNext()){
            int cAcesso = cPokestop.getColumnIndex("ultimoAcesso");

            access = new Date( cPokestop.getLong(cAcesso)) ;
        }

        cPokestop.close();

        if(access == null)
            p.setDisponivel(true);
        else{
            Date TempoAtual = Calendar.getInstance().getTime();
            long diffMs = TempoAtual.getTime() - access.getTime();
            p.setDisponivel(diffMs >= COOLDOWN_POKESTOP_MS);
        }

        InteracaoPokestop interac = new InteracaoPokestop(p, user, access);
        return interac;
    }

    public List<Pokemon> getPokemons(){
        //extrai do MAP todos os valores pokemon e junta em uma lista ordenada para retornar.
        List<Pokemon> pkmn = new ArrayList<>();

        for (Map.Entry<String, List<Pokemon>> entry : pokemons.entrySet()){
            //add listas de pokemon no final da lista a ser retornada
            pkmn.addAll(entry.getValue());
        }

        //ordena a lista a ser retornada baseado no número do pokemon
        Collections.sort(pkmn, new Comparator<Pokemon>() {
            @Override
            public int compare(Pokemon pk2, Pokemon pk1) {
                if(pk1.getNumero() > pk2.getNumero())
                    return -1;
                else if(pk1.getNumero() < pk2.getNumero())
                    return +1;
                return 0;
            }
        });

        //TODO: apagar testes de impressão lista pokemon
        for(Pokemon p : pkmn){
            Log.d("LISTA_PKMN", "Pokemon: " + p.getNome());
        }

        return pkmn;
    }

    private void verificarFim(AtomicInteger cont, int total, List<Pokestop> lista, AoCarregarPokestopsListener listener) {
        if (cont.incrementAndGet() == total) {
            listener.onPokestopsCarregados(lista);
        }
    }

    public void getPokestops(LatLng localizacaoUsuario, final AoCarregarPokestopsListener listener) {
        final List<Pokestop> listaFinal = new ArrayList<>();

        // Chama o nearby search para obter os lugares
        NearbySearch.run(localizacaoUsuario).addOnSuccessListener(response -> {
            List<Place> places = response.getPlaces();

            if (places.isEmpty()) {
                listener.onPokestopsCarregados(listaFinal);
                return;
            }

            final int total = places.size();
            final AtomicInteger processados = new AtomicInteger(0);

            for (Place place : places) {
                Pokestop pokestop = new Pokestop(place.getId(), place.getName());
                if (place.getLatLng() != null) {
                    pokestop.setlat(place.getLatLng().latitude);
                    pokestop.setlong(place.getLatLng().longitude);
                }

                // Chama a lógica de banco de dados
                processarBancoDeDados(pokestop);

                // Busca a imagem dos lugares usando o metodo especifico
                getPlaceImage(pokestop, place.getPhotoMetadatas(), () -> {
                    listaFinal.add(pokestop);
                    // Quando terminarem (fotos inclusas ou falhas), avisa o listener
                    if (processados.incrementAndGet() == total) {
                        listener.onPokestopsCarregados(listaFinal);
                    }
                });
            }
        }).addOnFailureListener(e -> Log.e("PGO", "Erro na busca: " + e.getMessage()));
    }

    // Metodo auxiliar apenas para limpar o getPokestops
    private void processarBancoDeDados(Pokestop pokestop) {
        Cursor c = BancoDadosSingleton.getInstance().buscar("pokestop",
                new String[]{"disponivel"}, "idPokestop = '" + pokestop.getID() + "'", "");

        if (c.getCount() > 0 && c.moveToNext()) {
            pokestop.setDisponivel(c.getInt(c.getColumnIndex("disponivel")) != 0);
        } else {
            ContentValues v = new ContentValues();
            v.put("idPokestop", pokestop.getID());
            v.put("latitude", pokestop.getlat());
            v.put("longitude", pokestop.getlongi());
            v.put("disponivel", true);
            BancoDadosSingleton.getInstance().inserir("Pokestop", v);
            pokestop.setDisponivel(true);
        }
        c.close();
    }

    // Recuperar imagem do local usando sdk places
    private void getPlaceImage(Pokestop pokestop, List<PhotoMetadata> photoMetadatas, Runnable onFinish) {
        if (photoMetadatas == null || photoMetadatas.isEmpty()) {
            Log.d("FOTO", "Sem foto para: " + pokestop.getNome());
            onFinish.run();
            return;
        }

        PlacesClient placesClient = Places.createClient(MyApp.getAppContext());
        FetchPhotoRequest photoRequest = FetchPhotoRequest.builder(photoMetadatas.get(0))
                .setMaxWidth(500)
                .setMaxHeight(300)
                .build();

        placesClient.fetchPhoto(photoRequest)
                .addOnSuccessListener(response -> {
                    pokestop.setFoto(response.getBitmap());
                    onFinish.run();
                })
                .addOnFailureListener(e -> {
                    Log.e("FOTO", "Erro ao baixar foto: " + e.getMessage());
                    onFinish.run();
                });
    }

    public Aparecimento[] getAparecimentos(){
        return this.aparecimentos;
    }

    protected List<Tipo> getTipos(){
        return tiposPokemon;
    }

    public List<Doce> getDoces() {
        return doces;
    }

    // ---------------------------------------------------------------------------------------
    // Ovos (no servidor). Todos os ovos são iguais; o servidor sorteia a espécie ao chocar.
    // ---------------------------------------------------------------------------------------

    public interface AoTerminarOvos {
        void sucesso(RespostaOvos resposta);
        // codigoHttp = 0 quando não houve resposta (sem conexão)
        void falha(int codigoHttp, String mensagem);
    }

    public interface AoTerminarOvo {
        void sucesso(Ovo ovo);
        void falha(int codigoHttp, String mensagem);
    }

    public List<Ovo> getOvos() { return ovos; }

    // Envia os km caminhados pendentes (POST /api/ovos/caminhada) e recebe a lista atualizada.
    // O servidor soma os km nos ovos incubados e choca os que completarem a distância:
    // a espécie já volta registrada no Diário e com o XP de chocar.
    public void sincronizarOvos(android.location.Location local, final AoTerminarOvos callback) {
        final android.content.Context ctx = MyApp.getAppContext();
        final double kmEnviados = teste.lucasvegi.pokemongooffline.Util.CaminhadaOvos.getKmPendentes(ctx);

        com.google.gson.JsonObject body = new com.google.gson.JsonObject();
        body.addProperty("km", kmEnviados);
        body.addProperty("latitude", local != null ? local.getLatitude() : 0);
        body.addProperty("longitude", local != null ? local.getLongitude() : 0);

        RetrofitClient.getApi().registrarCaminhada(body).enqueue(new retrofit2.Callback<RespostaOvos>() {
            @Override
            public void onResponse(retrofit2.Call<RespostaOvos> call, retrofit2.Response<RespostaOvos> response) {
                RespostaOvos resposta = response.body();
                if (!response.isSuccessful() || resposta == null) {
                    Log.e("OVOS", "Servidor recusou a caminhada (HTTP " + response.code() + "): " + motivoDoErro(response));
                    callback.falha(response.code(), motivoDoErro(response));
                    return;
                }

                teste.lucasvegi.pokemongooffline.Util.CaminhadaOvos.descontar(ctx, kmEnviados);
                atualizarOvosConhecidos(resposta.getOvos());
                for (Animal a : resposta.getChocados()) animaisCapturados.put(a.getId(), a);
                if (resposta.getProgresso() != null) {
                    salvarProgressoLocal(resposta.getProgresso().getXp(), resposta.getProgresso().getNivel());
                }
                Log.d("OVOS", String.format(java.util.Locale.US, "Caminhada enviada: %.3f km | ovos: %d | chocados: %d",
                        kmEnviados, resposta.getOvos().size(), resposta.getChocados().size()));
                callback.sucesso(resposta);
            }

            @Override
            public void onFailure(retrofit2.Call<RespostaOvos> call, Throwable t) {
                Log.e("OVOS", "Sem resposta ao enviar a caminhada: " + t.getMessage() + " (os km continuam guardados)");
                callback.falha(0, t.getMessage());
            }
        });
    }

    // Pega um ovo depois da interação com a UFVStop (POST /api/ovos). 409 = inventário cheio.
    public void pegarOvo(final AoTerminarOvo callback) {
        RetrofitClient.getApi().pegarOvo().enqueue(new retrofit2.Callback<Ovo>() {
            @Override
            public void onResponse(retrofit2.Call<Ovo> call, retrofit2.Response<Ovo> response) {
                if (response.isSuccessful() && response.body() != null) {
                    List<Ovo> novos = new ArrayList<>(ovos);
                    novos.add(response.body());
                    ovos = novos;
                    Log.d("OVOS", "Ovo " + response.body().getIdOvo() + " (" + response.body().getCor() + ") coletado");
                    callback.sucesso(response.body());
                } else {
                    Log.w("OVOS", "Ovo não coletado (HTTP " + response.code() + "): " + motivoDoErro(response));
                    callback.falha(response.code(), motivoDoErro(response));
                }
            }

            @Override
            public void onFailure(retrofit2.Call<Ovo> call, Throwable t) {
                callback.falha(0, t.getMessage());
            }
        });
    }

    // Coloca o ovo na incubadora (PATCH /api/ovos/:id/incubar). 409 = incubadoras ocupadas.
    public void incubarOvo(final int idOvo, final AoTerminarOvo callback) {
        RetrofitClient.getApi().incubarOvo(idOvo).enqueue(new retrofit2.Callback<Ovo>() {
            @Override
            public void onResponse(retrofit2.Call<Ovo> call, retrofit2.Response<Ovo> response) {
                if (response.isSuccessful() && response.body() != null) {
                    // A partir de agora a caminhada conta para os ovos
                    teste.lucasvegi.pokemongooffline.Util.CaminhadaOvos.setTemOvoIncubado(MyApp.getAppContext(), true);
                    callback.sucesso(response.body());
                } else {
                    callback.falha(response.code(), motivoDoErro(response));
                }
            }

            @Override
            public void onFailure(retrofit2.Call<Ovo> call, Throwable t) {
                callback.falha(0, t.getMessage());
            }
        });
    }

    private void atualizarOvosConhecidos(List<Ovo> lista) {
        ovos = new ArrayList<>(lista);
        boolean temIncubado = false;
        for (Ovo o : lista) if (o.isIncubado()) temIncubado = true;
        teste.lucasvegi.pokemongooffline.Util.CaminhadaOvos.setTemOvoIncubado(MyApp.getAppContext(), temIncubado);
    }

    // LEGADO (2026-11): sorteio local de Pokémon, desligado. O mapa usa sorteiaAparecimentosAnimais.
    public void sorteiaAparecimentos(double LatMin, double LatMax, double LongMin, double LongMax){

        int tamComum = pokemons.get("C").size();
        int tamIncomum = pokemons.get("I").size();
        int tamRaro = pokemons.get("R").size();
        int tamLendario = pokemons.get("L").size();

        Log.d("SORTEIO","C: " + tamComum + " I: "+ tamIncomum + " R: "+ tamRaro + " L: " + tamLendario);

        int contAparecimentos = 0;
        int totalComuns = 0; //valor a ser definido no sorteio de lendário

        int min = 0;
        int max;

        //obtem hora atual
        Map<String,String> tempo = TimeUtil.getHoraMinutoSegundoDiaMesAno();
        Log.d("TEMPO",tempo.get("hora") +":"+tempo.get("minuto")+":"+tempo.get("segundo")+" - "+tempo.get("dia")+"/"+tempo.get("mes")+"/"+tempo.get("ano")+" "+tempo.get("timezone"));

        //obtem valores a serem usado no critério de lendários
        int numIntSorteado = RandomUtil.randomIntInRange(1,101);
        int numIntSorteado2 = RandomUtil.randomIntInRange(1,101);
        int somaMinSegAtual = (Integer.parseInt(tempo.get("minuto")) + Integer.parseInt(tempo.get("segundo")));

        Log.d("SORTEIO","NumInt: " + numIntSorteado + " NumInt2: " + numIntSorteado2 + " SomaMinSeg: " + somaMinSegAtual);

        //define se sorteia lendário
        if(!sorteouLendario && numIntSorteado % 2 == 0 && numIntSorteado2 % 2 == 0 && somaMinSegAtual % 2 != 0){
            sorteouLendario = true;
            totalComuns = 5;

            //sorteia pokemons lendário
            for(int i = 0; i < 1; i++){
                max = tamLendario;
                int sorteio = RandomUtil.randomIntInRange(min,max);

                Aparecimento ap = new Aparecimento();
                ap.setLatitude(RandomUtil.randomDoubleInRange(LatMin, LatMax));
                ap.setLongitude(RandomUtil.randomDoubleInRange(LongMin, LongMax));
                ap.setPokemon(pokemons.get("L").get(sorteio));

                this.aparecimentos[contAparecimentos] = ap;
                Log.d("SORTEIO","LENDÁRIO: " + aparecimentos[contAparecimentos].getPokemon().getNome());

                contAparecimentos++;
            }
        }
        else{
            sorteouLendario = false;
            totalComuns = 6;
        }

        //sorteia pokemons comuns
        for(int i = 0; i < totalComuns; i++){
            max = tamComum;
            int sorteio = RandomUtil.randomIntInRange(min,max);

            Aparecimento ap = new Aparecimento();
            ap.setLatitude(RandomUtil.randomDoubleInRange(LatMin, LatMax));
            ap.setLongitude(RandomUtil.randomDoubleInRange(LongMin, LongMax));
            ap.setPokemon(pokemons.get("C").get(sorteio));

            this.aparecimentos[contAparecimentos] = ap;
            Log.d("SORTEIO","COMUM: " + aparecimentos[contAparecimentos].getPokemon().getNome());

            contAparecimentos++;
        }

        //sorteia pokemons incomuns
        for(int i = 0; i < 3; i++){
            max = tamIncomum;
            int sorteio = RandomUtil.randomIntInRange(min,max);

            Aparecimento ap = new Aparecimento();
            ap.setLatitude(RandomUtil.randomDoubleInRange(LatMin, LatMax));
            ap.setLongitude(RandomUtil.randomDoubleInRange(LongMin, LongMax));
            ap.setPokemon(pokemons.get("I").get(sorteio));

            this.aparecimentos[contAparecimentos] = ap;
            Log.d("SORTEIO","INCOMUM: " + aparecimentos[contAparecimentos].getPokemon().getNome());

            contAparecimentos++;
        }

        //sorteia pokemons raros
        for(int i = 0; i < 1; i++){
            max = tamRaro;
            int sorteio = RandomUtil.randomIntInRange(min,max);

            Aparecimento ap = new Aparecimento();
            ap.setLatitude(RandomUtil.randomDoubleInRange(LatMin, LatMax));
            ap.setLongitude(RandomUtil.randomDoubleInRange(LongMin, LongMax));
            ap.setPokemon(pokemons.get("R").get(sorteio));

            this.aparecimentos[contAparecimentos] = ap;
            Log.d("SORTEIO","RARO: " + aparecimentos[contAparecimentos].getPokemon().getNome());

            contAparecimentos++;
        }
    }

    // Meia-largura do quadrado ao redor do jogador onde os animais sorteados são espalhados
    private static final double RAIO_SPAWN_KM = 0.3;

    // Último sorteio (feito na abertura ou no mapa): o mapa reaproveita o da abertura se for recente
    // e perto. O lock impede o sorteio da abertura e o do mapa de rodarem ao mesmo tempo.
    private final Object lockSorteio = new Object();
    private long ultimoSorteioEm = 0;
    private double ultimoSorteioLat, ultimoSorteioLng;

    // Spawn de animais reais: o sorteio (habitat + VGI + hábito/horário + chuva + eventos) é feito no
    // próprio aparelho por SorteioDeAparicoes, com os dados guardados pelo DadosDoJogo. Os logs
    // da tag SPAWN_LOCAL explicam quem foi puxado/rejeitado e por quê. Aqui o app só espalha os
    // animais sorteados no quadrado de ±300 m ao redor do jogador.
    // Não depende do servidor (só da chuva, no Open-Meteo, com limite de 5 s): as capturas do
    // jogador (rótulo novo/conhecido) são carregadas DEPOIS, por quem chama, com
    // carregarCapturasSeNecessario(), para o Render "dormindo" não atrasar os animais.
    // A catalogação continua sendo validada no servidor (registrarCapturaAnimal).
    // SÍNCRONO: rode fora da UI thread (thread de sorteio do MapActivity ou da SplashActivity).
    public void sorteiaAparecimentosAnimais(double latitude, double longitude) {
        synchronized (lockSorteio) {
            sortearNoQuadrado(latitude, longitude);
        }
    }

    // true se o último sorteio foi há menos de validadeMs e a menos de RAIO_SPAWN_KM do ponto.
    // Se houver um sorteio em andamento (ex.: o da abertura), espera ele terminar.
    public boolean temSorteioRecente(double latitude, double longitude, long validadeMs) {
        synchronized (lockSorteio) {
            if (ultimoSorteioEm == 0 || System.currentTimeMillis() - ultimoSorteioEm >= validadeMs) return false;
            float[] metros = new float[1];
            android.location.Location.distanceBetween(latitude, longitude, ultimoSorteioLat, ultimoSorteioLng, metros);
            return metros[0] <= RAIO_SPAWN_KM * 1000;
        }
    }

    private void sortearNoQuadrado(double latitude, double longitude) {
        // Quadrado de ±300 m ao redor do jogador
        double kmPorGrauLongitude = 111.320 * Math.cos(latitude / 180.0 * Math.PI);
        double deltaLat = RAIO_SPAWN_KM / 111.1;
        double deltaLng = RAIO_SPAWN_KM / kmPorGrauLongitude;
        double latMin = latitude - deltaLat, latMax = latitude + deltaLat;
        double lngMin = longitude - deltaLng, lngMax = longitude + deltaLng;

        DadosDoJogo dados = DadosDoJogo.getInstance();
        if (!dados.temDados()) {
            // Ainda não leu a cópia guardada no aparelho (ex.: sorteio da abertura)
            dados.carregarDoBanco();
        }
        if (!dados.temDados()) {
            // Instalação nova: o download da abertura do mapa ainda não terminou ou falhou
            dados.baixarDoServidor();
        }
        if (!dados.temDados()) {
            Log.w("SPAWN_LOCAL", "Sem dados guardados nem conexão: mantidos os animais anteriores.");
            return;
        }

        // Open-Meteo (resultado reaproveitado por 15 min); sem conexão, considera que não chove
        boolean chovendo = ClimaAtual.estaChovendo(latitude, longitude);

        SorteioDeAparicoes.Registro log = msg -> Log.d("SPAWN_LOCAL", msg);
        List<Animal> animais = SorteioDeAparicoes.sortear(latitude, longitude, 10, System.currentTimeMillis(),
                chovendo, dados.getAnimais(), dados.getEventos(), dados.getRelatosAprovados(), log);

        // Etapa final do relatório do sorteio (o resto sai de dentro do SorteioDeAparicoes)
        SorteioDeAparicoes.etapa(log, 9, "POSIÇÃO NO MAPA",
                "cada animal sorteado cai num ponto aleatório do quadrado de ±300 m ao redor do jogador");
        Aparecimento[] novos = new Aparecimento[animais.size()];
        for (int i = 0; i < animais.size(); i++) {
            Animal a = animais.get(i);
            Aparecimento ap = new Aparecimento();
            ap.setAnimal(a);
            ap.setLatitude(RandomUtil.randomDoubleInRange(latMin, latMax));
            ap.setLongitude(RandomUtil.randomDoubleInRange(lngMin, lngMax));
            novos[i] = ap;

            boolean temFoto = a.getFotoUrl() != null && !a.getFotoUrl().isEmpty();
            log.log(String.format(java.util.Locale.US, "   %2d. %-28s → %.5f, %.5f%s", i + 1,
                    a.getNomePopular() + " (id " + a.getId() + ")", ap.getLatitude(), ap.getLongitude(),
                    temFoto ? "" : "   (sem foto: marcador padrão)"));
        }
        aparecimentos = novos;
        ultimoSorteioEm = System.currentTimeMillis();
        ultimoSorteioLat = latitude;
        ultimoSorteioLng = longitude;
        SorteioDeAparicoes.rodape(log, "Total no mapa: " + novos.length + " animal(is) na área de ±300 m");
    }

    // GET /api/capturas/me síncrono, só enquanto ainda não carregou com sucesso. Chamado depois do
    // sorteio (rode fora da UI thread); até carregar, a captura esconde o rótulo novo/conhecido.
    public void carregarCapturasSeNecessario() {
        if (capturasCarregadas) return;
        try {
            retrofit2.Response<List<Animal>> response = RetrofitClient.getApi().getMinhasCapturas().execute();
            if (response.isSuccessful() && response.body() != null) {
                setIdsAnimaisCapturados(response.body());
            } else {
                Log.e("CAPTURAS", "Erro ao carregar capturas: HTTP " + response.code() + " (tenta de novo no próximo ciclo)");
            }
        } catch (java.io.IOException e) {
            Log.e("CAPTURAS", "Falha ao carregar capturas: " + e.getMessage() + " (tenta de novo no próximo ciclo)");
        }
    }

    // Substitui o conjunto pela lista completa vinda do servidor (Diário ou carga inicial) e
    // guarda a cópia local do Diário, usada no Diário e no relato VGI quando não há conexão
    public void setIdsAnimaisCapturados(List<Animal> capturados) {
        synchronized (animaisCapturados) {
            animaisCapturados.clear();
            for (Animal a : capturados) animaisCapturados.put(a.getId(), a);
        }
        capturasCarregadas = true;
        DadosDoJogo.getInstance().salvarDiario(TokenManager.getLogin(MyApp.getAppContext()), capturados);
        Log.d("CAPTURAS", "Espécies já obtidas: " + capturados.size());
    }

    public boolean isCapturasCarregadas() {
        return capturasCarregadas;
    }

    public boolean isAnimalCapturado(int idAnimal) {
        return animaisCapturados.containsKey(idAnimal);
    }

    // Cópia das espécies já obtidas (para a busca do VGI). Vazia se ainda não carregou.
    public List<Animal> getAnimaisCapturados() {
        synchronized (animaisCapturados) {
            return new ArrayList<>(animaisCapturados.values());
        }
    }

    // POST /api/capturas da captura feita no mapa. O servidor valida a área, grava e devolve o
    // progresso (xp/nivel), que passa a ser o valor local.
    public void registrarCapturaAnimal(Aparecimento ap) {
        final Animal animal = ap.getAnimal();
        com.google.gson.JsonObject body = new com.google.gson.JsonObject();
        body.addProperty("idAnimal", animal.getId());
        body.addProperty("latitude", ap.getLatitude());
        body.addProperty("longitude", ap.getLongitude());

        RetrofitClient.getApi().registrarCaptura(body).enqueue(new retrofit2.Callback<com.google.gson.JsonObject>() {
            @Override
            public void onResponse(retrofit2.Call<com.google.gson.JsonObject> call, retrofit2.Response<com.google.gson.JsonObject> response) {
                com.google.gson.JsonObject resposta = response.body();
                if (response.isSuccessful() && resposta != null) {
                    animaisCapturados.put(animal.getId(), animal);
                    // Só com a lista completa carregada; senão a cópia seria trocada por uma parcial
                    if (capturasCarregadas) {
                        DadosDoJogo.getInstance().salvarDiario(TokenManager.getLogin(MyApp.getAppContext()), getAnimaisCapturados());
                    }
                    if (resposta.has("progresso") && resposta.get("progresso").isJsonObject()) {
                        com.google.gson.JsonObject p = resposta.getAsJsonObject("progresso");
                        salvarProgressoLocal(p.get("xp").getAsInt(), p.get("nivel").getAsInt());
                    }
                    Log.d("CATALOGACAO", "Servidor ACEITOU " + animal.getNomePopular()
                            + " | " + descreverProgresso(resposta));
                } else {
                    Log.e("CATALOGACAO", "Servidor RECUSOU " + animal.getNomePopular()
                            + " (HTTP " + response.code() + "): " + motivoDoErro(response));
                    Toast.makeText(MyApp.getAppContext(), "Não foi possível registrar a captura de "
                            + animal.getNomePopular() + " no servidor.", Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(retrofit2.Call<com.google.gson.JsonObject> call, Throwable t) {
                Log.e("CATALOGACAO", "Sem resposta do servidor para " + animal.getNomePopular()
                        + ": " + t.getMessage() + " (catalogação não registrada)");
                Toast.makeText(MyApp.getAppContext(), "Sem conexão: a captura de "
                        + animal.getNomePopular() + " não foi registrada.", Toast.LENGTH_LONG).show();
            }
        });
    }

    public interface AoRegistrarTroca {
        void sucesso();
        void falha(String motivo);
    }

    // Registra no servidor a espécie RECEBIDA numa troca por Bluetooth (POST /api/capturas,
    // origem "troca"). Sem XP; o servidor só aceita se o parceiro tiver a espécie. Quem deu a
    // espécie continua com ela.
    public void registrarTroca(final Animal recebido, String idParceiro, double latitude, double longitude,
                               final AoRegistrarTroca callback) {
        com.google.gson.JsonObject body = new com.google.gson.JsonObject();
        body.addProperty("idAnimal", recebido.getId());
        body.addProperty("latitude", latitude);
        body.addProperty("longitude", longitude);
        body.addProperty("origem", "troca");
        body.addProperty("idUsuarioParceiro", idParceiro);

        RetrofitClient.getApi().registrarCaptura(body).enqueue(new retrofit2.Callback<com.google.gson.JsonObject>() {
            @Override
            public void onResponse(retrofit2.Call<com.google.gson.JsonObject> call, retrofit2.Response<com.google.gson.JsonObject> response) {
                if (response.isSuccessful()) {
                    animaisCapturados.put(recebido.getId(), recebido);
                    Log.d("TROCA", "Servidor registrou a troca: " + recebido.getNomePopular());
                    callback.sucesso();
                } else {
                    String motivo = motivoDoErro(response);
                    Log.e("TROCA", "Servidor RECUSOU a troca (HTTP " + response.code() + "): " + motivo);
                    callback.falha(motivo);
                }
            }

            @Override
            public void onFailure(retrofit2.Call<com.google.gson.JsonObject> call, Throwable t) {
                callback.falha("sem conexão com o servidor");
            }
        });
    }

    // "XP 1240, nível 2" a partir do progresso devolvido pelo POST /api/capturas
    private static String descreverProgresso(com.google.gson.JsonObject resposta) {
        if (resposta.has("progresso") && resposta.get("progresso").isJsonObject()) {
            com.google.gson.JsonObject p = resposta.getAsJsonObject("progresso");
            return "XP " + p.get("xp").getAsInt() + ", nível " + p.get("nivel").getAsInt();
        }
        return "sem progresso na resposta";
    }

    // Motivo da recusa enviado pela API ({"error", "details"}), ex.: "Localização fora da área
    // de ocorrência deste animal." ou "Este animal não está ativo neste horário."
    private static String motivoDoErro(retrofit2.Response<?> response) {
        try {
            okhttp3.ResponseBody corpo = response.errorBody();
            if (corpo == null) return "sem detalhes";
            com.google.gson.JsonObject erro = new com.google.gson.JsonParser().parse(corpo.string()).getAsJsonObject();
            if (erro.has("details")) return erro.get("details").getAsString();
            if (erro.has("error")) return erro.get("error").getAsString();
            return erro.toString();
        } catch (Exception e) {
            return "sem detalhes (" + e.getMessage() + ")";
        }
    }

    // Marca o usuário como o único com sessão aberta e o carrega na memória.
    // A fonte da verdade da sessão é o TokenManager; a coluna temSessao é mantida coerente.
    private void abrirSessao(String login){
        ContentValues nao = new ContentValues();
        nao.put("temSessao", "NAO");
        BancoDadosSingleton.getInstance().atualizar("usuario", nao, "temSessao = ?", new String[]{"SIM"});

        ContentValues sim = new ContentValues();
        sim.put("temSessao", "SIM");
        BancoDadosSingleton.getInstance().atualizar("usuario", sim, "login = ?", new String[]{login});

        daoUsuario(login);
    }

    // Chamado após TODO login/cadastro online: espelha o perfil da nuvem no SQLite.
    // Upsert: se o usuário já existe no aparelho, só atualiza (capturas, doces e ovos dele
    // continuam lá); se não existe, cria. Nunca apaga dados de outros usuários.
    public synchronized void salvarUsuarioDaNuvem(String login, PerfilUsuario perfil){
        this.perfilUsuario = perfil;

        ContentValues valores = new ContentValues();
        valores.put("nome", perfil.getNome() != null ? perfil.getNome() : login);
        valores.put("sexo", perfil.getSexo() != null ? perfil.getSexo() : "M");
        valores.put("foto", ""); // coluna local herdada; o servidor não guarda foto de perfil
        valores.put("nivel", perfil.getNivel());
        valores.put("xp", perfil.getXp());
        if (perfil.getDtCadastro() != null) valores.put("dtCadastro", perfil.getDtCadastro());

        int atualizados = BancoDadosSingleton.getInstance().atualizar("usuario", valores, "login = ?", new String[]{login});

        if (atualizados == 0) {
            if (perfil.getDtCadastro() == null) {
                Map<String,String> ts = TimeUtil.getHoraMinutoSegundoDiaMesAno();
                valores.put("dtCadastro", ts.get("dia")+"/"+ts.get("mes")+"/"+ts.get("ano")+" "+ts.get("hora")+":"+ts.get("minuto")+":"+ts.get("segundo"));
            }
            valores.put("login", login);
            valores.put("temSessao", "NAO");
            BancoDadosSingleton.getInstance().inserir("usuario", valores);
        }

        abrirSessao(login);
    }

    // Encerra a sessão: limpa a memória e os tokens. Os dados locais do usuário (capturas,
    // doces, ovos e relatos VGI pendentes) ficam guardados para o próximo login dele.
    public synchronized boolean logoutUser(){
        if (user != null) {
            ContentValues valores = new ContentValues();
            valores.put("temSessao", "NAO");
            BancoDadosSingleton.getInstance().atualizar("usuario", valores, "login = ?", new String[]{user.getLogin()});
        }

        user = null;
        perfilUsuario = null;
        ovos = new ArrayList<>();
        teste.lucasvegi.pokemongooffline.Util.CaminhadaOvos.limpar(MyApp.getAppContext());
        aparecimentos = new Aparecimento[0];
        ultimoSorteioEm = 0;
        animaisCapturados.clear();
        capturasCarregadas = false;

        TokenManager.limpar(MyApp.getAppContext());
        return true;
    }

    // Há sessão quando existe refresh token salvo E o dono dele está no SQLite.
    // Não depende de internet nem de senha: é isso que permite abrir o jogo offline.
    public boolean temSessao(){
        if (!TokenManager.temSessao(MyApp.getAppContext())) return false;
        return daoUsuario(TokenManager.getLogin(MyApp.getAppContext()));
    }

    public Pokemon convertPokemonSerializableToObject(Pokemon pkmn) {
        //obtem lista de pokemons da controladora geral
        List<Pokemon> listPkmn = this.getPokemons();
        Pokemon pkmnAux = null;

        //procura na lista de pokemons da controladora o pokemon parâmetro.
        for (Pokemon pokemon : listPkmn) {
            if (pokemon.getNumero() == pkmn.getNumero()) {
                pkmnAux = pokemon;
                break;
            }
        }

        return pkmnAux;
    }

    public boolean aumentaXp(String evento) {
        final int xpRecebido = getXpEvento(evento);
        final int nivelAtual = getUsuario().getNivel();
        final int xpAtual = getUsuario().getXp();
        final int xpMax = xpMaximo(nivelAtual);
        int xpFinal = xpAtual, nivelFinal = nivelAtual;

        if((xpAtual + xpRecebido) >= xpMax) {
            xpFinal = (xpAtual + xpRecebido) - xpMax;
            nivelFinal++;

            if(nivelFinal > 40) {
                nivelFinal = 40;
                xpFinal = xpMaximo(nivelFinal);
            }

            getUsuario().setNivel(nivelFinal);
        } else {
            xpFinal = xpAtual + xpRecebido;
        }

        getUsuario().setXp(xpFinal);

        ContentValues valores = new ContentValues();
        valores.put("nivel", nivelFinal);
        valores.put("xp", xpFinal);

        int count = BancoDadosSingleton.getInstance().atualizar("usuario", valores, "login = ?", new String[]{getUsuario().getLogin()});

        if(count == 1) {
            Toast.makeText(MyApp.getAppContext(), "Você ganhou " + xpRecebido + " de XP", Toast.LENGTH_SHORT).show();

            if(nivelFinal > nivelAtual) {
                Toast.makeText(MyApp.getAppContext(), "Parabéns! Você avançou para o nível " + nivelFinal, Toast.LENGTH_SHORT).show();
            }
        }

        // Só informa a ação; o backend decide o XP. A captura é contabilizada pelo POST /api/capturas.
        if (evento.equals("pokestop") || evento.equals("choca")) {
            enviarAcaoXp(evento);
        }

        return count == 1;
    }

    // PATCH /api/usuarios/me/progresso com {"acao": evento}; a resposta do servidor é a fonte da verdade
    private void enviarAcaoXp(final String evento) {
        com.google.gson.JsonObject body = new com.google.gson.JsonObject();
        body.addProperty("acao", evento);

        RetrofitClient.getApi().atualizarProgresso(body).enqueue(new retrofit2.Callback<com.google.gson.JsonObject>() {
            @Override
            public void onResponse(retrofit2.Call<com.google.gson.JsonObject> call, retrofit2.Response<com.google.gson.JsonObject> response) {
                com.google.gson.JsonObject usuario = response.body();
                if (response.isSuccessful() && usuario != null && usuario.has("xp") && usuario.has("nivel")) {
                    salvarProgressoLocal(usuario.get("xp").getAsInt(), usuario.get("nivel").getAsInt());
                } else {
                    Log.e("XP", "Erro ao enviar ação '" + evento + "': " + response.code());
                }
            }

            @Override
            public void onFailure(retrofit2.Call<com.google.gson.JsonObject> call, Throwable t) {
                Log.e("XP", "Falha ao enviar ação '" + evento + "': " + t.getMessage());
            }
        });
    }

    // Busca o perfil da nuvem e atualiza XP/nível locais. Necessário para refletir XP que o
    // servidor concede sem ação do app (ex.: +200 quando um relato VGI é aprovado no painel web).
    // aoAtualizar (opcional) roda na UI thread só se o progresso foi atualizado. Silencioso se offline.
    public void atualizarProgressoDaNuvem(final Runnable aoAtualizar) {
        if (getUsuario() == null) return;

        RetrofitClient.getApi().getMeuPerfil().enqueue(new retrofit2.Callback<PerfilUsuario>() {
            @Override
            public void onResponse(retrofit2.Call<PerfilUsuario> call, retrofit2.Response<PerfilUsuario> response) {
                PerfilUsuario perfil = response.body();
                if (!response.isSuccessful() || perfil == null) {
                    Log.e("XP", "Erro ao atualizar o perfil: " + response.code());
                    return;
                }
                perfilUsuario = perfil;
                salvarProgressoLocal(perfil.getXp(), perfil.getNivel());
                if (aoAtualizar != null) aoAtualizar.run();
            }

            @Override
            public void onFailure(retrofit2.Call<PerfilUsuario> call, Throwable t) {
                Log.w("XP", "Sem conexão para atualizar o perfil: " + t.getMessage());
            }
        });
    }

    // Sobrescreve o progresso local (memória + SQLite) com os valores do servidor
    private void salvarProgressoLocal(int xp, int nivel) {
        if (getUsuario() == null) return;

        getUsuario().setXp(xp);
        getUsuario().setNivel(nivel);

        ContentValues valores = new ContentValues();
        valores.put("xp", xp);
        valores.put("nivel", nivel);
        BancoDadosSingleton.getInstance().atualizar("usuario", valores, "login = ?", new String[]{getUsuario().getLogin()});
    }

    public int xpMaximo(int nivelUsuario) {
        return nivelUsuario*1000;
    }

    public int getXpEvento(String evento) {
        switch(evento) {
            case "captura":
                return 20;
            case "evolui":
                return 200;
            case "pokestop":
                return 50;
            case "choca":
                return 100;
            default:
                return 0;
        }
    }
}
