package teste.lucasvegi.pokemongooffline.Controller;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Toast;

import androidx.core.app.ActivityCompat;
import androidx.fragment.app.FragmentActivity;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptor;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import teste.lucasvegi.pokemongooffline.Model.Animal;
import teste.lucasvegi.pokemongooffline.Model.RegistroDiario;
import teste.lucasvegi.pokemongooffline.Model.RetrofitClient;
import teste.lucasvegi.pokemongooffline.R;
import teste.lucasvegi.pokemongooffline.Util.ImagemRemotaUtil;
import teste.lucasvegi.pokemongooffline.Util.RedeUtil;
import teste.lucasvegi.pokemongooffline.Util.ViewUnitsUtil;

// Mapa do Diário: mostra onde cada espécie do Diário do jogador foi obtida.
// Os registros vêm do servidor (GET /api/capturas/me/registros), com o ponto, a data e a
// origem (catalogação, ovo ou troca). Cada registro vira um marcador com a foto da espécie,
// o mesmo pin do mapa principal. Logs: tag MAPA_DIARIO.
// (Antes lia a tabela antiga de Pokémon, que nada mais preenche.)
public class MapCapturasActivity extends FragmentActivity implements OnMapReadyCallback {

    private static final String TAG = "MAPA_DIARIO";
    private static final float ZOOM_UM_REGISTRO = 17f;
    private static final int MARGEM_ENQUADRAMENTO_DP = 64;

    private GoogleMap map;
    private List<RegistroDiario> registros;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_map_capturas);

        SupportMapFragment frag = (SupportMapFragment) getSupportFragmentManager().findFragmentById(R.id.mapaCapturas);
        frag.getMapAsync(this);

        buscarRegistros();
    }

    public void clickVoltar(View v) {
        finish();
    }

    private void buscarRegistros() {
        if (!RedeUtil.temInternet(this)) {
            Toast.makeText(this, "Sem conexão. Conecte-se para ver o Mapa do Diário.", Toast.LENGTH_LONG).show();
            return;
        }

        RetrofitClient.getApi().getMeusRegistros().enqueue(new Callback<List<RegistroDiario>>() {
            @Override
            public void onResponse(Call<List<RegistroDiario>> call, Response<List<RegistroDiario>> response) {
                if (isFinishing() || isDestroyed()) return;
                if (!response.isSuccessful() || response.body() == null) {
                    Log.e(TAG, "Servidor recusou a busca dos registros (HTTP " + response.code() + ")");
                    Toast.makeText(MapCapturasActivity.this, "Não foi possível carregar o Mapa do Diário.",
                            Toast.LENGTH_LONG).show();
                    return;
                }
                registros = response.body();
                Log.d(TAG, registros.size() + " registros recebidos");
                plotarSeProntos();
            }

            @Override
            public void onFailure(Call<List<RegistroDiario>> call, Throwable t) {
                if (isFinishing() || isDestroyed()) return;
                Log.e(TAG, "Sem resposta ao buscar os registros: " + t.getMessage());
                Toast.makeText(MapCapturasActivity.this, "Sem conexão. Conecte-se para ver o Mapa do Diário.",
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    @Override
    public void onMapReady(GoogleMap googleMap) {
        map = googleMap;
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            map.setMyLocationEnabled(true);
        }
        map.setBuildingsEnabled(true);
        map.setMapType(GoogleMap.MAP_TYPE_HYBRID);

        plotarSeProntos();
    }

    // O mapa e a resposta do servidor chegam em ordem qualquer: plota quando os dois existirem
    private void plotarSeProntos() {
        if (map == null || registros == null) return;

        LatLngBounds.Builder enquadramento = new LatLngBounds.Builder();
        int plotados = 0;
        LatLng ultimo = null;

        for (RegistroDiario registro : registros) {
            Animal especie = registro.getAnimal();
            if (especie == null || !registro.temPosicao()) continue;

            LatLng ponto = new LatLng(registro.getLatitude(), registro.getLongitude());
            final Marker marcador = map.addMarker(new MarkerOptions()
                    .position(ponto)
                    .title(especie.getNomePopular())
                    .snippet(registro.getDescricaoOrigem()));

            // Começa com o marcador padrão e troca pela foto da espécie quando ela carregar
            ImagemRemotaUtil.carregarPinMapa(especie.getFotoUrl(), new ImagemRemotaUtil.AoCarregarPin() {
                @Override
                public void carregado(BitmapDescriptor icone) {
                    if (!isFinishing() && !isDestroyed()) marcador.setIcon(icone);
                }
            });

            enquadramento.include(ponto);
            ultimo = ponto;
            plotados++;
        }

        Log.d(TAG, plotados + " registros no mapa (" + (registros.size() - plotados) + " sem posição)");

        if (plotados == 0) {
            Toast.makeText(this, "Seu Diário ainda não tem registros no mapa.", Toast.LENGTH_LONG).show();
        } else if (plotados == 1) {
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(ultimo, ZOOM_UM_REGISTRO));
        } else {
            final LatLngBounds limites = enquadramento.build();
            final int margem = (int) ViewUnitsUtil.convertDpToPixel(MARGEM_ENQUADRAMENTO_DP);
            try {
                map.moveCamera(CameraUpdateFactory.newLatLngBounds(limites, margem));
            } catch (IllegalStateException mapaSemTamanho) {
                // newLatLngBounds precisa do tamanho do mapa: se o layout ainda não terminou, espera
                map.setOnMapLoadedCallback(new GoogleMap.OnMapLoadedCallback() {
                    @Override
                    public void onMapLoaded() {
                        map.moveCamera(CameraUpdateFactory.newLatLngBounds(limites, margem));
                    }
                });
            }
        }
    }
}
