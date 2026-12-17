package labd2m.ufv.animaliumgo.Controller;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Looper;
import android.util.Log;
import android.view.WindowManager;
import android.webkit.WebView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;

import labd2m.ufv.animaliumgo.Model.ControladoraFachadaSingleton;
import labd2m.ufv.animaliumgo.R;
import labd2m.ufv.animaliumgo.Util.LoaderGif;
import labd2m.ufv.animaliumgo.Util.TokenManager;

import android.util.Log;

public class SplashActivity extends Activity {

    private final int LOCATION_PERMISSION = 1;
    boolean permissao_local = false;
    private WebView webView;
    private TextView versaoApp;
    private static int SPLASH_TIME_OUT = 6000;
    private MediaPlayer mp;

    // Sorteio já na abertura: usa a última posição conhecida se tiver menos de 2 min
    private static final long POSICAO_RECENTE_MS = 2 * 60 * 1000L;
    private LocationManager lm;
    private LocationListener ouvintePosicao; // != null enquanto espera a posição pedida ao GPS

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        // O Places é inicializado no MyApp, com a chave de chaves.properties

        // A lista de espécies é baixada e guardada pelo DadosDoJogo ao abrir o mapa

        configuraViewInicio();
        if (ActivityCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED && ActivityCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED)
            // Android 12+: FINE e COARSE juntas (o jogador pode escolher "aproximada")
            ActivityCompat.requestPermissions(this, new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION,
                    android.Manifest.permission.ACCESS_COARSE_LOCATION}, LOCATION_PERMISSION);
        else {
            iniciarPreSorteio();
            configuraSomAbertura();
        }
        //espera um tempo antes de ir para a proxima tela
        /*new Handler().postDelayed(new Runnable() {
            @Override
            public void run() {
                Intent i = new Intent(getApplicationContext(), MapActivity.class);
                startActivity(i);
                finish();
            }
        }, SPLASH_TIME_OUT);*/

    }

    @Override
    protected void onResume() {
        super.onResume();

    }

    @Override
    protected void onDestroy() {
        // A abertura acabou antes de o GPS responder: o mapa sorteia quando tiver a posição
        if (lm != null && ouvintePosicao != null) lm.removeUpdates(ouvintePosicao);
        super.onDestroy();
    }

    // Sorteio já durante a abertura: assim que o GPS acha o jogador, os animais são sorteados
    // enquanto a música toca, e o mapa abre com eles prontos (o MapActivity reaproveita o sorteio
    // se ele for recente e perto). O tempo da abertura também cobre o Render "acordando".
    // Só é chamado com a permissão de localização concedida.
    @SuppressLint("MissingPermission")
    private void iniciarPreSorteio() {
        // Sem sessão o jogador vai para o login: não há para quem sortear
        if (!TokenManager.temSessao(this)) return;
        try {
            lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
            if (lm == null) return;

            // 1) Posição recente que o aparelho já conhece: sorteia na hora
            Location recente = null;
            for (String provedor : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER}) {
                if (!lm.isProviderEnabled(provedor)) continue;
                Location l = lm.getLastKnownLocation(provedor);
                if (l != null && System.currentTimeMillis() - l.getTime() < POSICAO_RECENTE_MS
                        && (recente == null || l.getAccuracy() < recente.getAccuracy())) {
                    recente = l;
                }
            }
            if (recente != null) {
                preSortear(recente);
                return;
            }

            // 2) Senão, pede uma única posição e sorteia quando ela chegar
            String provedor = lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ? LocationManager.GPS_PROVIDER
                    : lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) ? LocationManager.NETWORK_PROVIDER : null;
            if (provedor == null) {
                Log.d("SORTEIO", "Abertura: localização desligada, o mapa sorteia depois");
                return;
            }
            ouvintePosicao = new LocationListener() {
                @Override
                public void onLocationChanged(Location location) {
                    ouvintePosicao = null;
                    preSortear(location);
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
            };
            lm.requestSingleUpdate(provedor, ouvintePosicao, Looper.getMainLooper());
        } catch (Exception e) {
            // Sem localização na abertura, o mapa sorteia normalmente quando o GPS responder
            Log.e("SORTEIO", "Abertura: não foi possível pedir a posição (" + e.getMessage() + ")");
        }
    }

    private static void preSortear(final Location posicao) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Log.d("SPAWN_LOCAL", "Sorteio feito durante a abertura do jogo (o mapa já abre com estes animais)");
                    ControladoraFachadaSingleton controladora = ControladoraFachadaSingleton.getInstance();
                    controladora.sorteiaAparecimentosAnimais(posicao.getLatitude(), posicao.getLongitude());
                    // Rótulo novo/conhecido: também acorda o Render enquanto a música toca
                    controladora.carregarCapturasSeNecessario();
                } catch (Exception e) {
                    Log.e("SORTEIO", "Erro no sorteio da abertura", e);
                }
            }
        }).start();
    }

    protected void configuraViewInicio(){
        //Mantem a tela de splash ligada enquanto ela é exibida.
        WindowManager.LayoutParams params = this.getWindow().getAttributes();
        params.flags = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON;

        //Configura web view loader carregamento do app
        webView = (WebView) findViewById(R.id.loaderSplash);
        LoaderGif.mostrar(webView);

        //exibe versão do app dinamicamente
        versaoApp = (TextView) findViewById(R.id.versaoApp);

        //OBTEM A VERSÃO DO APLICATIVO
        try {
            PackageInfo pInfo = getPackageManager().getPackageInfo(getPackageName(), 0);
            String version = pInfo.versionName;
            versaoApp.setText("v. " + version);
        }catch (Exception e){
            Log.e("SPLASH","ERRO: " + e.getMessage());
        }
    }

    protected void configuraSomAbertura(){
        try {
            mp = MediaPlayer.create(this, R.raw.abertura2);
            mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer mediaPlayer) {
                    //Executa quando a musica de abertura acaba
                    if(ControladoraFachadaSingleton.getInstance().temSessao()) {
                        Intent i = new Intent(getBaseContext(), MapActivity.class);
                        startActivity(i);
                        finish();
                    }else {
                        Intent i = new Intent(getBaseContext(), LoginActivity.class);
                        startActivity(i);
                        finish();
                    }
                }
            });
            mp.start();
        }catch (Exception e){
            Log.e("SPLASH","ERRO: " + e.getMessage());
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        switch (requestCode){
            case LOCATION_PERMISSION: {
                if (algumaConcedida(grantResults)) {
                    Toast.makeText(this, "Permissão concedida", 5000);
                    Log.d("PERMISSAO", "DEIXOU USAR CAMERA");
                    permissao_local=true;
                    iniciarPreSorteio();
                    configuraSomAbertura();
                }
                else {
                    Toast.makeText(this, "Permissão Necessária para saber seu local", 5000);
                    Log.d("PERMISSAO", "NAO DEIXOU USAR GPS");
                    permissao_local=true;
                    configuraSomAbertura();
                }
            }
        }
    }

    // A localização aproximada (só COARSE) também serve para o jogo
    private static boolean algumaConcedida(int[] grantResults) {
        for (int r : grantResults) {
            if (r == PackageManager.PERMISSION_GRANTED) return true;
        }
        return false;
    }
}
