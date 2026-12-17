package labd2m.ufv.animaliumgo.Controller;

import android.annotation.SuppressLint;
import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.location.Criteria;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.webkit.WebView;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;
import androidx.fragment.app.FragmentActivity;

import com.google.android.gms.maps.CameraUpdate;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptor;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.CameraPosition;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.Polyline;
import com.google.android.gms.maps.model.PolylineOptions;

import java.io.ByteArrayOutputStream;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import labd2m.ufv.animaliumgo.Model.Animal;
import labd2m.ufv.animaliumgo.Model.DadosDoJogo;
import labd2m.ufv.animaliumgo.Util.CaminhadaOvos;
import labd2m.ufv.animaliumgo.Util.RedeUtil;
import labd2m.ufv.animaliumgo.Model.AoCarregarUfvstopsListener;
import labd2m.ufv.animaliumgo.Model.Aparecimento;
import labd2m.ufv.animaliumgo.Model.ControladoraFachadaSingleton;
import labd2m.ufv.animaliumgo.Model.Ufvstop;
import labd2m.ufv.animaliumgo.R;
import labd2m.ufv.animaliumgo.Util.BitmapUtil;
import labd2m.ufv.animaliumgo.Util.ImagemRemotaUtil;
import labd2m.ufv.animaliumgo.Util.ViewUnitsUtil;
import labd2m.ufv.animaliumgo.Model.SincronizadorVgi;
import labd2m.ufv.animaliumgo.Model.RetrofitClient;
import labd2m.ufv.animaliumgo.Util.directionshelpers.PointsParser;
import labd2m.ufv.animaliumgo.Util.directionshelpers.TaskLoadedCallback;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MapActivity extends FragmentActivity implements LocationListener, GoogleMap.OnMarkerClickListener, Runnable, TaskLoadedCallback, OnMapReadyCallback {
    public GoogleMap map;
    public LocationManager lm;
    public Criteria criteria;
    public String provider;
    private SupportMapFragment frag;

    Marker marcador_Permissao = null;
    boolean permissao_cam = false;
    boolean permissao_local = false;
    private final int CAMERA_PERMISSION = 1;
    private final int LOCATION_PERMISSION = 2;
    // Rota a pé desenhada no mapa e o marcador (animal ou UFVStop) até onde ela vai
    public Polyline currentPolyline;
    public Marker alvoDaRota;

    public int TEMPO_REQUISICAO_LATLONG = 5000;
    public int DISTANCIA_MIN_METROS = 0;
    // Altura reservada no rodapé do mapa para o menu flutuante (cartão + margem)
    private static final int ALTURA_MENU_DP = 96;
    public int intervaloEntreSorteiosEmMinutos = 1;     //USADO PARA DETERMINAR INTERVALO DE TEMPO ENTRE SORTEIOS DE ESPECIES
    public double distanciaMinimaParaBatalhar = 150.0;  //USADO PARA DETERMINAR A DISTÂNCIA MINIMA NECESSÁRIA PARA BATALHAR COM UM ESPECIES

    public Marker eu;
    public WebView webViewLoader;
    public boolean primeiraPosicao = true;
    public boolean continuaSorteando = true;

    //usado no onActivityResult
    public final static int MENU_PERFIL = 1;
    public final static int MENU_MAPA = 2;
    public final static int MENU_DIARIO = 3;
    public final static int MENU_OVOS = 4;
    public final static int MENU_VGI_CAMERA = 5;

    public List<Aparecimento> aparecimentos;
    public Map<Marker,Aparecimento> aparecimentoMap; //dicionário para ajudar no momento de clicar em pontos
    public Map<Marker,Ufvstop> ufvstopMap; //dicionário para ajudar no momento de clicar em pontos
    public Marker LastUfvstopMarker = null;

    public Marker LatMin;
    public Marker LatMax;
    public Marker LongMin;
    public Marker LongMax;

    public Location posicaoAtual, posicaoInit;
    private BitmapDescriptor iconeMale, iconeFemale;
    private BitmapDescriptor iconeUfvstopPerto, iconeUfvstopLonge, iconeUfvstopPertoUnable, iconeUfvstopLongeUnable;

    MediaPlayer mp; //música do mapa

    // Só fica true depois que a sessão foi restaurada e a tela montada.
    // Até lá, onStart e onLocationChanged não podem usar o usuário nem o mapa.
    private boolean telaInicializada = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Infla o layout logo de cara: o usuário vê a tela do mapa, não uma tela branca
        setContentView(R.layout.activity_map);

        // Quando o Android mata o processo (ex.: câmera aberta pela VgiActivity), a controladora
        // volta vazia. Criá-la (getInstance) e restaurar a sessão (temSessao) lê o banco inteiro,
        // então isso é feito FORA da UI Thread.
        new Thread(new Runnable() {
            @Override
            public void run() {
                boolean sessaoOk;
                try {
                    ControladoraFachadaSingleton controladora = ControladoraFachadaSingleton.getInstance();
                    // Mesmo lock usado na VgiActivity: evita duas threads restaurando a sessão ao mesmo tempo
                    synchronized (controladora) {
                        sessaoOk = controladora.getUsuario() != null || controladora.temSessao();
                    }
                } catch (Exception e) {
                    Log.e("MAPA", "Erro ao restaurar sessão", e);
                    sessaoOk = false;
                }

                final boolean restaurou = sessaoOk;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing() || isDestroyed()) return;

                        if (!restaurou) {
                            startActivity(new Intent(MapActivity.this, LoginActivity.class));
                            finish();
                            return;
                        }

                        inicializarTela();
                    }
                });

                // Dados do sorteio local: primeiro a versão guardada no aparelho (funciona sem
                // internet), depois a versão atual do servidor. Logs: tag DADOS_JOGO.
                if (restaurou) {
                    try {
                        DadosDoJogo dados = DadosDoJogo.getInstance();
                        dados.carregarDoBanco();
                        dados.baixarDoServidor();
                    } catch (Exception e) {
                        Log.e("DADOS_JOGO", "Erro ao preparar os dados do sorteio", e);
                    }
                }
            }
        }).start();
    }

    // Tudo o que antes vinha depois do setContentView no onCreate (roda na UI Thread)
    private void inicializarTela() {
        frag = (SupportMapFragment) getSupportFragmentManager().findFragmentById(R.id.mapa);
        frag.getMapAsync(this);
        //criando MediaPlayer ao criar a activity para evitar null pointer exception
        mp = MediaPlayer.create(getBaseContext(), R.raw.tema_rota_1);

        //aloca lista e Map
        aparecimentos = new ArrayList<Aparecimento>();
        aparecimentoMap = new HashMap<Marker, Aparecimento>();

        //aloca map de ufvstops
        ufvstopMap = new HashMap<Marker, Ufvstop>();

        alvoDaRota = null;

        //Configura web view loader sorteio de especie
        webViewLoader = (WebView) findViewById(R.id.imgLoader);
        labd2m.ufv.animaliumgo.Util.LoaderGif.mostrar(webViewLoader);
        webViewLoader.setVisibility(View.GONE);

        //Escolhe imagem do botão de perfil de acordo com o sexo do usuário
        ImageButton imgPerfil = (ImageButton) findViewById(R.id.botaoPerfil);
        if(ControladoraFachadaSingleton.getInstance().getUsuario().getSexo().equals("M"))
            imgPerfil.setImageResource(R.drawable.male_profile);
        else
            imgPerfil.setImageResource(R.drawable.female_profile);

        //Configura o nome do usuário abaixo do botão de perfil
        TextView txtNomeUser = (TextView) findViewById(R.id.txtNomeUser);
        txtNomeUser.setText(ControladoraFachadaSingleton.getInstance().getUsuario().getLogin());
        PackageManager packageManager = getPackageManager();

        // Cria os ícones do usuário no onCreate para evitar criar um bitmap toda vez que um onLocationChanged acontecer
        iconeMale = BitmapUtil.getBitmapDescriptor(getResources(), R.drawable.male_grande, 150, 220);
        iconeFemale = BitmapUtil.getBitmapDescriptor(getResources(), R.drawable.female_grande, 150, 220);

        // Cria os ícones dos ufvstops
        iconeUfvstopPerto = BitmapUtil.getBitmapDescriptor(getResources(), R.drawable.ufvstop_perto_grande, 140, 220);
        iconeUfvstopLonge = BitmapUtil.getBitmapDescriptor(getResources(), R.drawable.ufvstop_longe_grande, 140, 220);
        iconeUfvstopPertoUnable = BitmapUtil.getBitmapDescriptor(getResources(), R.drawable.ufvstop_perto_unable_grande, 140, 220);
        iconeUfvstopLongeUnable = BitmapUtil.getBitmapDescriptor(getResources(), R.drawable.ufvstop_longe_unable_grande, 140, 220);

        boolean hasCam = packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA);
        if (hasCam)
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED)
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, CAMERA_PERMISSION);

        telaInicializada = true;

        // O onStart já passou enquanto a sessão era restaurada, então a localização começa aqui
        iniciarLocalizacao();

        // App aberto com sessão: envia os relatos VGI que este usuário fez sem internet
        SincronizadorVgi.sincronizarPendentes();
    }

    @Override
    protected void onStart() {
        super.onStart();

        // Na primeira abertura, quem chama é o inicializarTela(), quando a sessão estiver pronta
        if (!telaInicializada) return;

        iniciarLocalizacao();
    }

    private void iniciarLocalizacao() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED && ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestLocationPermission();
        } else {
            configuraCriterioLocation();
            iniciaGeolocation(this);
            if(map != null)
                map.setMyLocationEnabled(true);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        try {
            //pausa a música
            if(mp != null)
                mp.pause();
        }catch (Exception e){
            Log.e("MAPA", "ERRO: " + e.getMessage());
        }
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        try {
            //reinicia a música
            if(mp != null)
                mp.start();
        }catch (Exception e){
            Log.e("MAPA", "ERRO: " + e.getMessage());
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        try {
            if (LastUfvstopMarker != null && posicaoAtual != null) {
                Ufvstop p = ufvstopMap.get(LastUfvstopMarker);
                if (p != null) {
                    // Atualiza o marcador com o estado atualizado do banco
                    LastUfvstopMarker.setIcon(getIconeParaUfvstop(p, posicaoAtual));
                }
            }
            if(mp != null && !mp.isPlaying()) mp.start();
        } catch (Exception e) { Log.e("RESUME", e.getMessage()); }
    }

    @Override
    protected void onDestroy() {
        // lm é null se a tela fechou antes de iniciar a localização (sessão expirada, sem permissão...)
        if (lm != null) lm.removeUpdates(this);
        Log.d("PROVEDOR", "Provedor " + provider + " parado!");

        continuaSorteando = false; //para a thread de sorteio

        try {
            //entrega o recurso de música para o sistema
            mp.release();
        }catch (Exception e){
            Log.e("MAPA", "ERRO: " + e.getMessage());
        }

        super.onDestroy();
    }

    @Override
    public void onLocationChanged(Location location) {
        posicaoAtual = location;

        // Distância para chocar os ovos: somada no aparelho, sem requisições (ver CaminhadaOvos)
        CaminhadaOvos.registrar(this, location);

        // Após a recriação, o GPS já está "quente" e a localização pode chegar antes do onMapReady.
        // Sem isso, map.animateCamera() abaixo dá NullPointerException.
        // A posição fica guardada; a próxima atualização (5s) faz o resto com o mapa pronto.
        if (!telaInicializada || map == null) return;

        // A sessão pode ter sido encerrada (ex.: refresh token recusado) enquanto o GPS ainda roda
        if (ControladoraFachadaSingleton.getInstance().getUsuario() == null) return;

        LatLng personagem = new LatLng(location.getLatitude(),location.getLongitude());

        //Remove o personagem para atualizar a sua posição
        if(eu != null) {
            eu.remove();
        }

        if(alvoDaRota != null){
            double distanciaAlvo = getDistanciaAnimal(eu, alvoDaRota);
            if(distanciaAlvo <= distanciaMinimaParaBatalhar){
                Toast.makeText(this,"Você já está perto de " + alvoDaRota.getTitle() + "!\n" +
                        "Toque no marcador para interagir.", Toast.LENGTH_LONG).show();
            }
        }

        //Escolhe imagem do personagem de acordo com o sexo
        //mapa é carregado de forma assincrona
        if(map != null) {
            // Define qual ícone usar com base no sexo
            BitmapDescriptor iconeUsuario;

            if (ControladoraFachadaSingleton.getInstance().getUsuario().getSexo().equals("M")) {
                iconeUsuario = iconeMale;
            } else {
                iconeUsuario = iconeFemale;
            }

            // Adiciona o marcador usando o ícone pré-carregado
            eu = map.addMarker(new MarkerOptions()
                    .position(personagem)
                    .icon(iconeUsuario));
        }
        //centraliza a camera na primeira vez que obtiver a posição
        if(primeiraPosicao) {
            //CameraUpdate cameraUpdate = CameraUpdateFactory.newLatLngZoom(personagem, 18);

            CameraUpdate c = CameraUpdateFactory.newCameraPosition(
                    new CameraPosition.Builder()
                            .target(personagem)
                            .tilt(60)
                            .zoom(18)
                            .build());

            map.animateCamera(c);
            primeiraPosicao = false;
            posicaoInit = location;
            //inicia a thread de sorteio de especie
            new Thread(this).start();

            //inicia a música do mapa - rota 1 quando obtem localização do usuário
            mp.setLooping(true);
            mp.start();

            plotarUfvstops();
        }

        //se o jogador se afasta 200m do ultimo ponto onde atualizamos as ufvstops
        //atualizamos as ufvstops novamente e plotamos os especies
        double deltaDistancia = posicaoAtual.distanceTo(posicaoInit);
        if (deltaDistancia > 200.00) {
            posicaoInit = posicaoAtual;
            limparUfvstops();
            plotarUfvstops();
        }
        else
            atualizaUfvstops();
        Log.i("GPS", "NOVA LOCALIZAÇÂO");
    }

    @Override
    public void onStatusChanged(String provider, int status, Bundle extras) {

    }

    @Override
    public void onProviderEnabled(String provider) {

    }

    @Override
    public void onProviderDisabled(String provider) {

    }

    public void configuraCriterioLocation() {
        lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        criteria = new Criteria();

        PackageManager packageManager = getPackageManager();
        boolean hasGPS = packageManager.hasSystemFeature(PackageManager.FEATURE_LOCATION_GPS);

        if (hasGPS) {
            criteria.setAccuracy(Criteria.ACCURACY_FINE);
            Log.i("LOCATION", "usando GPS");
        } else {
            criteria.setAccuracy(Criteria.ACCURACY_COARSE);
            Log.i("LOCATION", "usando WI-FI ou dados");
        }
    }

    @SuppressLint("MissingPermission")
    public void iniciaGeolocation(Context ctx) {
        //obtem o melhor provedor habilitado com o critério
        provider = lm.getBestProvider(criteria, true);

        if (provider == null) {
            Log.e("PROVEDOR", "Nenhum provedor encontrado");
        } else {
            Log.i("PROVEDOR", "Esta sendo utilizado o provedor " + provider);

            lm.requestLocationUpdates(provider, TEMPO_REQUISICAO_LATLONG, DISTANCIA_MIN_METROS, (LocationListener) ctx);
        }
    }

    @Override
    public boolean onMarkerClick(Marker marker) {
        String tag = "";
        if (marker.getTag() != null)
            tag = marker.getTag().toString();

        if ("animal".equals(tag)) {
            if (!marker.equals(eu)) {
                double distanciaAnimal = getDistanciaAnimal(eu, marker);
                double distanciaMin = distanciaMinimaParaBatalhar;

                //TODO: diminuir a distância entre jogador e especie
                if (distanciaAnimal <= distanciaMin) {
                    // Sem internet o servidor não registraria a catalogação: nem começa o encontro,
                    // e o animal continua no mapa para tentar de novo com conexão
                    if (!RedeUtil.temInternet(this)) {
                        Toast.makeText(this, "Sem conexão. Conecte-se à internet para catalogar este animal.",
                                Toast.LENGTH_LONG).show();
                        return true;
                    }
                    try {
                        //pausa a música
                        mp.pause();
                        Aparecimento ap = aparecimentoMap.get(marker);
                        Intent it = new Intent(this, CapturaActivity.class);
                        it.putExtra("aparecimento", ap);

                        startActivity(it);

                        if (marker.equals(alvoDaRota)) apagarRota();
                        marker.remove();
                    } catch (Exception e) {
                        Log.e("CliqueMarker", "Erro: " + e.getMessage());
                    }
                } else {
                    // Fora do alcance: traça a rota até o animal (tocar de novo apaga)
                    if (alternarRota(marker)) {
                        DecimalFormat df = new DecimalFormat("0.##");
                        Toast.makeText(this, "Você está a " + df.format(distanciaAnimal) + " metros do " + marker.getTitle() + ".\n" +
                                "Aproxime-se pelo menos " + df.format(distanciaAnimal - distanciaMin) + " metros!", Toast.LENGTH_LONG).show();
                    }
                }
            }
        }
        if ("ufvstop".equals(tag)) {
            Location locUfvstop = new Location(provider);
            locUfvstop.setLatitude(marker.getPosition().latitude);
            locUfvstop.setLongitude(marker.getPosition().longitude);
            double distUfvstop = getDistanciaUfvstop(eu, locUfvstop);

            Log.d("UFVSTOP_DISTANCIA", "Distância até " + marker.getTitle() + ": " + distUfvstop + " metros");

            double distMin = distanciaMinimaParaBatalhar; //enquanto nao decidimos uma distancia apropriada deixar a mesma da batalha
            if (distUfvstop > distMin) {
                // Fora do alcance: traça a rota até a UFVStop (tocar de novo apaga)
                if (alternarRota(marker)) {
                    DecimalFormat df = new DecimalFormat("0.##");
                    Toast.makeText(this, "Você está a " + df.format(distUfvstop) + " metros do " + marker.getTitle() + ".\n" + "Aproxime-se pelo menos " + df.format(distUfvstop - distMin) + " metros!", Toast.LENGTH_LONG).show();
                }
            } else {
                if (marker.equals(alvoDaRota)) apagarRota();
                //Pega o ufvstop equivalente ao marcado no mapa e iniciar a tela do ufvstop
                Ufvstop ufvstop = ufvstopMap.get(marker);
                Intent it = new Intent(this, UfvstopActivity.class);
                //salvar a imagem e ufvstop para recuperacao dos dados na outra activity
                ByteArrayOutputStream stream = new ByteArrayOutputStream();
                Bitmap foto = ufvstop.getFoto();
                if (foto != null)
                    ufvstop.getFoto().compress(Bitmap.CompressFormat.PNG, 80, stream);
                byte[] byteArray = stream.toByteArray();

                LastUfvstopMarker = marker;
                it.putExtra("foto", byteArray);
                it.putExtra("ufvstop", ufvstop);
                startActivity(it);
            }
        }
        return false;
    }


    public void requestLocationPermission(){
        //verifica se precisa explicar a permissão
        if (ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.ACCESS_FINE_LOCATION)
                || ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.ACCESS_COARSE_LOCATION)
        ) {

            //pede permissão
            ActivityCompat.requestPermissions(this
                    , new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}
                    , LOCATION_PERMISSION
            );

            Toast.makeText(this
                    , "Permita o acesso a localização do dispositivo para\n" +
                            "medir a distância até o local selecionado."
                    , Toast.LENGTH_LONG).show();

        } else {
            //pede permissão
            ActivityCompat.requestPermissions(this
                    , new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}
                    , LOCATION_PERMISSION
            );
        }
    }

    @SuppressLint("MissingPermission")
    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        switch (requestCode){
            case CAMERA_PERMISSION: {
                if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                    permissao_cam = true;
                    Toast.makeText(this, "Permissão concedida", Toast.LENGTH_LONG).show();
                }
                else {
                    permissao_cam = true;
                    Toast.makeText(this, "Permissão Necessária para usar a camera", Toast.LENGTH_LONG).show();
                    Log.d("PERMISSAO", "NAO DEIXOUUUUUUU");
                }
            }
            case LOCATION_PERMISSION: {
                // FINE ou só COARSE (Android 12+: o jogador pode escolher localização aproximada)
                if (grantResults.length > 1 && (grantResults[0] == PackageManager.PERMISSION_GRANTED
                        || grantResults[1] == PackageManager.PERMISSION_GRANTED)) {
                    configuraCriterioLocation();
                    iniciaGeolocation(this);
                    if(map != null)
                        map.setMyLocationEnabled(true);
                }
            }
        }
    }

    public void limparUfvstops() {
        try {
            for (Map.Entry<Marker, Ufvstop> entry : ufvstopMap.entrySet()) {
                Log.d("LimparMarker", "UFVStop: " + entry.getKey().getTitle());
                entry.getKey().remove();
            }
            //limpa o dicionário de marcadores de UFVStops
            ufvstopMap.clear();

        } catch (Exception e) {
            Log.e("LimparMarker", "ERRO: " + e.getMessage());
        }
    }

    public void atualizaUfvstops(){
        try {
            if (posicaoAtual == null) return;

            for (Map.Entry<Marker, Ufvstop> entry : ufvstopMap.entrySet()) {
                Marker marker = entry.getKey();
                Ufvstop p = entry.getValue();

                if(marker != null && p != null){
                    marker.setIcon(getIconeParaUfvstop(p, posicaoAtual));
                }
            }

        } catch (Exception e) {
            Log.e("LimparMarker", "ERRO: " + e.getMessage());
        }
    }

    private BitmapDescriptor getIconeParaUfvstop(Ufvstop p, Location playerLoc) {
        // Sincroniza com o banco de dados
        ControladoraFachadaSingleton.getInstance().getUltimaInteracao(p);

        // calcula distância
        Location stopLoc = new Location("");
        stopLoc.setLatitude(p.getlat());
        stopLoc.setLongitude(p.getlongi());
        double distancia = playerLoc.distanceTo(stopLoc);

        boolean noAlcance = distancia < distanciaMinimaParaBatalhar;
        boolean disponivel = p.getDisponivel();

        // Retorna o ícone correto
        if (noAlcance && disponivel) return iconeUfvstopPerto;
        if (!noAlcance && disponivel) return iconeUfvstopLonge;
        if (noAlcance && !disponivel) return iconeUfvstopPertoUnable;
        return iconeUfvstopLongeUnable;
    }
    // -------------------------------------------------------------------------------------------
    // Rota a pé até um animal ou UFVStop fora do alcance (RF-A11). A rota vem do servidor
    // (GET /api/rotas), que consulta a API Directions: a chave do Google não fica no app.
    // -------------------------------------------------------------------------------------------

    // Tocar num alvo novo traça a rota; tocar de novo no mesmo alvo apaga.
    // Devolve true quando começou uma rota nova (para mostrar a distância).
    private boolean alternarRota(Marker alvo) {
        if (alvo.equals(alvoDaRota)) {
            apagarRota();
            return false;
        }
        apagarRota();
        alvoDaRota = alvo;
        tracarRota(alvo);
        return true;
    }

    private void apagarRota() {
        if (currentPolyline != null) currentPolyline.remove();
        currentPolyline = null;
        alvoDaRota = null;
    }

    private void tracarRota(final Marker alvo) {
        if (eu == null) return;
        LatLng de = eu.getPosition();
        LatLng para = alvo.getPosition();
        // String.valueOf usa sempre ponto decimal (String.format em português usaria vírgula)
        String origem = String.valueOf(de.latitude) + "," + String.valueOf(de.longitude);
        String destino = String.valueOf(para.latitude) + "," + String.valueOf(para.longitude);

        RetrofitClient.getApi().getRota(origem, destino).enqueue(new Callback<ResponseBody>() {
            @Override
            public void onResponse(Call<ResponseBody> call, Response<ResponseBody> response) {
                // O jogador pode ter trocado ou apagado o alvo enquanto a rota chegava
                if (isFinishing() || !alvo.equals(alvoDaRota)) return;
                if (!response.isSuccessful() || response.body() == null) {
                    falhaNaRota("HTTP " + response.code());
                    return;
                }
                try {
                    // Mesmo JSON da API Directions: o parser antigo desenha a rota (onTaskDone)
                    new PointsParser(MapActivity.this, "walking").execute(response.body().string());
                } catch (java.io.IOException e) {
                    falhaNaRota(e.getMessage());
                }
            }

            @Override
            public void onFailure(Call<ResponseBody> call, Throwable t) {
                if (isFinishing() || !alvo.equals(alvoDaRota)) return;
                falhaNaRota(t.getMessage());
            }
        });
    }

    private void falhaNaRota(String motivo) {
        Log.e("ROTA", "Não foi possível traçar a rota: " + motivo);
        alvoDaRota = null;
        Toast.makeText(this, "Não foi possível traçar a rota agora.", Toast.LENGTH_SHORT).show();
    }

    public void limparMarcadores(){
        try{
            //itera no dicionário de marcadores de aparecimentos
            for (Map.Entry<Marker, Aparecimento> entry : aparecimentoMap.entrySet()){
                Log.d("LimparMarker", "Animal: " + entry.getKey().getTitle());
                entry.getKey().remove();
            }
            //limpa o dicionário de marcadores de aparecimentos
            aparecimentoMap.clear();
            apagarRota();
        }catch (Exception e){
            Log.e("LimparMarker","ERRO: " + e.getMessage());
        }
    }

    public void plotarUfvstops() {
        // Pegamos a posição atual do marcador do jogador
        if (eu != null) {
            LatLng posicaoUsuario = eu.getPosition();

            ControladoraFachadaSingleton.getInstance().getUfvstops(posicaoUsuario, new AoCarregarUfvstopsListener() {
                @Override
                public void onUfvstopsCarregados(List<Ufvstop> lista) {
                    // A resposta da rede pode chegar depois que a tela já foi fechada
                    if (isFinishing() || isDestroyed() || map == null) return;

                    for (Ufvstop p : lista) {
                        BitmapDescriptor iconeRef = getIconeParaUfvstop(p, posicaoAtual);

                        Marker ufvstopMarker = map.addMarker(new MarkerOptions()
                                .position(new LatLng(p.getlat(), p.getlongi()))
                                .title(p.getNome())
                                .icon(iconeRef)
                                .alpha(1));

                        ufvstopMarker.setTag("ufvstop");
                        ufvstopMap.put(ufvstopMarker, p);
                    }
                }
            });
        } else {
            Log.w("MAPA", "UFVStops não buscados: o marcador do jogador ainda não existe");
        }
    }


    public void plotarMarcadores() {
        try {
            Aparecimento [] apVet = ControladoraFachadaSingleton.getInstance().getAparecimentos();

            for(int i = 0; i < apVet.length; i++){
                Animal animal = apVet[i].getAnimal();
                if (animal == null) continue;
                Log.d("PlotarMarker", "Animal: " + animal.getNomePopular() + " Lat: " + apVet[i].getLatitude() + " Long: " + apVet[i].getLongitude());

                // Marcador padrão na hora; o ícone pequeno (foto do animal, 32dp) entra quando baixar
                final Marker pontoAnimal = map.addMarker(new MarkerOptions().
                        icon(BitmapDescriptorFactory.defaultMarker()).
                        position(new LatLng(apVet[i].getLatitude(), apVet[i].getLongitude())).
                        title(animal.getNomePopular()));
                pontoAnimal.setTag("animal");

                //adiciona marcador no dicionário
                aparecimentoMap.put(pontoAnimal,apVet[i]);

                ImagemRemotaUtil.carregarPinMapa(animal.getFotoUrl(), icone -> {
                    // o download pode chegar depois do próximo sorteio, quando o marcador já saiu do mapa
                    if (aparecimentoMap.containsKey(pontoAnimal)) pontoAnimal.setIcon(icone);
                });
            }
        }catch (Exception e){
            Log.e("PlotarMarker","ERRO: " + e.getMessage());
        }
    }

    public double getDistanciaAnimal(Marker jogador, Marker esp){
        //cria location do jogador para ver distância
        Location locJogador = new Location(provider);
        locJogador.setLatitude(jogador.getPosition().latitude);
        locJogador.setLongitude(jogador.getPosition().longitude);

        //cria location do especie para ver distância
        Location locAnimal = new Location(provider);
        locAnimal.setLatitude(esp.getPosition().latitude);
        locAnimal.setLongitude(esp.getPosition().longitude);

        return locJogador.distanceTo(locAnimal);
    }

    public double getDistanciaUfvstop(Marker jogador, Location locUfvstop2){
        //cria location do jogador para ver distância
        Location locJogador = new Location(provider);
        locJogador.setLatitude(jogador.getPosition().latitude);
        locJogador.setLongitude(jogador.getPosition().longitude);

        return locJogador.distanceTo(locUfvstop2);
    }

    public void calcularLatLongMinMaxParaSorteio(Location location){
        //Sorteia os animais reais no próprio aparelho, no quadrado de ±300 m ao redor do jogador
        //(síncrono: estamos na thread de sorteio). O sorteio antigo por raridade (sorteiaAparecimentos)
        //foi desligado. Logs: tag SPAWN_LOCAL.
        ControladoraFachadaSingleton.getInstance().sorteiaAparecimentosAnimais(
                location.getLatitude(), location.getLongitude());
        mostrarAnimaisSorteados();
    }

    //atualiza o mapa na thread principal com os animais do último sorteio
    private void mostrarAnimaisSorteados() {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (isFinishing() || isDestroyed() || map == null) return;
                limparMarcadores();
                plotarMarcadores();
            }
        });
    }

    private void mostrarLoader(final boolean visivel) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                webViewLoader.setVisibility(visivel ? View.VISIBLE : View.GONE);
            }
        });
    }

    public void plotarMarcadorLatLongMinMax(Location location, double minLat, double maxLat, double minLong, double maxLong){
        if(LatMin != null && LatMax != null && LongMin != null && LongMax != null){
            LatMin.remove();
            LatMax.remove();
            LongMin.remove();
            LongMax.remove();
        }
        LatMin = map.addMarker(new MarkerOptions().position(new LatLng(minLat, location.getLongitude())).title("LatMin"));
        LatMax = map.addMarker(new MarkerOptions().position(new LatLng(maxLat, location.getLongitude())).title("LatMax"));
        LongMin = map.addMarker(new MarkerOptions().position(new LatLng(location.getLatitude(), minLong)).title("LongMin"));
        LongMax = map.addMarker(new MarkerOptions().position(new LatLng(location.getLatitude(), maxLong)).title("LongMax"));
    }

    public void clickDiario(View v){
        //Toast.makeText(this,"Diario",Toast.LENGTH_SHORT).show();

        Intent it = new Intent(this, DiarioActivity.class);
        startActivityForResult(it, MENU_DIARIO);
    }

    public void clickPerfil(View v){
        //Toast.makeText(this,"Perfil",Toast.LENGTH_SHORT).show();

        Intent it = new Intent(this, PerfilActivity.class);
        startActivityForResult(it,MENU_PERFIL);
    }

    public void clickMapaCaptura(View v){
        //Toast.makeText(this,"Mapa de Capturas",Toast.LENGTH_SHORT).show();

        Intent it = new Intent(this, MapCapturasActivity.class);
        startActivityForResult(it, MENU_MAPA);
    }

    public void clickOvo(View v){
        //Toast.makeText(this,"Ovo",Toast.LENGTH_SHORT).show();

        Intent it = new Intent(this, OvosActivity.class);
        it.putExtra("location", posicaoAtual);
        startActivityForResult(it, MENU_OVOS);
    }

    public void clickVgi(View v) {
        if(mp != null && mp.isPlaying()) mp.pause();
        Intent it = new Intent(this, VgiActivity.class);

        if (posicaoAtual != null) {
            it.putExtra("latitude", posicaoAtual.getLatitude());
            it.putExtra("longitude", posicaoAtual.getLongitude());
        }

        startActivity(it);
    }

    // Tempo mínimo com o loader na tela, para ele não só piscar quando o sorteio é instantâneo
    private static final long LOADER_MINIMO_MS = 1500;

    @Override
    public void run() {
        ControladoraFachadaSingleton controladora = ControladoraFachadaSingleton.getInstance();
        long intervaloMs = TimeUnit.MINUTES.toMillis(intervaloEntreSorteiosEmMinutos);
        boolean primeiroCiclo = true;

        while (continuaSorteando) {
            try {
                Log.d("SORTEIO","Acordou a Thread de sorteio!");

                if (primeiroCiclo && controladora.temSorteioRecente(
                        posicaoAtual.getLatitude(), posicaoAtual.getLongitude(), intervaloMs)) {
                    // Os animais já foram sorteados durante a abertura (SplashActivity): só plota
                    Log.d("SORTEIO","Usando os animais sorteados na abertura do jogo");
                    mostrarAnimaisSorteados();
                } else {
                    // Loader visível durante o sorteio de verdade (mínimo de LOADER_MINIMO_MS)
                    mostrarLoader(true);
                    long inicio = System.currentTimeMillis();
                    calcularLatLongMinMaxParaSorteio(posicaoAtual);
                    long restante = LOADER_MINIMO_MS - (System.currentTimeMillis() - inicio);
                    if (restante > 0) Thread.sleep(restante);
                    mostrarLoader(false);
                }
                primeiroCiclo = false;

                // Depois dos animais no mapa: rótulo novo/conhecido da captura (pode esperar o servidor)
                controladora.carregarCapturasSeNecessario();

                Thread.sleep(intervaloMs);
            } catch (InterruptedException e) {
                return;
            } catch (Exception e) {
                // Um ciclo com erro não pode parar o sorteio para sempre: tenta de novo no próximo
                Log.e("SORTEIO","ERRO: " + e.getMessage(), e);
                mostrarLoader(false);
                try {
                    Thread.sleep(intervaloMs);
                } catch (InterruptedException ie) {
                    return;
                }
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if(requestCode == MENU_PERFIL && resultCode == MENU_PERFIL){
            //Logout
            Intent intent = new Intent(this,LoginActivity.class);
            startActivity(intent);
            finish();
        }

        if (requestCode == MENU_VGI_CAMERA && resultCode == RESULT_OK) {
            // Como a câmera já salvou a foto gigante no arquivo para nós,
            // só precisamos pegar o caminho do arquivo e abrir a próxima tela
            java.io.File photoFile = new java.io.File(getCacheDir(), "foto_avistamento.jpg");

            Intent it = new Intent(this, VgiActivity.class);
            it.putExtra("caminho_foto", photoFile.getAbsolutePath());
            startActivity(it);
        }
    }

    @Override
    public void onMapReady(GoogleMap googleMap) {
        map = googleMap;
        //configura o mapa
        map.clear();
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED || ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED)
            map.setMyLocationEnabled(true);

        map.setBuildingsEnabled(true);
        map.setMapType(GoogleMap.MAP_TYPE_HYBRID);
        map.setOnMarkerClickListener(this); //marcadores clicaveis

        // O menu flutua sobre o rodapé do mapa: o padding mantém o logotipo do Google e os
        // controles do mapa acima dele (com a barra antiga, voltar para 0)
        map.setPadding(0, 0, 0, (int) ViewUnitsUtil.convertDpToPixel(ALTURA_MENU_DP));
        //map.setOnPoiClickListener(this); //label do maps clicavel
    }

    @Override
    public void onTaskDone(Object... values) {
        // A rota foi apagada enquanto era calculada
        if (alvoDaRota == null || map == null) return;
        if(currentPolyline!=null) {
            currentPolyline.remove();
        }
        currentPolyline = map.addPolyline((PolylineOptions) values[0]);
    }

    @Override
    public void onPointerCaptureChanged(boolean hasCapture) {

    }
}