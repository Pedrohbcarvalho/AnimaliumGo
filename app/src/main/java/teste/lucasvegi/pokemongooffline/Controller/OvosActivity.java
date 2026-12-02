package teste.lucasvegi.pokemongooffline.Controller;

import android.app.Activity;
import android.content.Intent;
import android.location.Location;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

import teste.lucasvegi.pokemongooffline.Model.Animal;
import teste.lucasvegi.pokemongooffline.Model.ControladoraFachadaSingleton;
import teste.lucasvegi.pokemongooffline.Model.Ovo;
import teste.lucasvegi.pokemongooffline.Model.RespostaOvos;
import teste.lucasvegi.pokemongooffline.R;
import teste.lucasvegi.pokemongooffline.Util.ImagemRemotaUtil;
import teste.lucasvegi.pokemongooffline.Util.RedeUtil;
import teste.lucasvegi.pokemongooffline.Util.ViewUnitsUtil;
import teste.lucasvegi.pokemongooffline.View.AdapterOvos;

// Tela de ovos. Os ovos ficam no servidor: ao abrir, a tela envia os km caminhados que o
// aparelho acumulou (CaminhadaOvos) e recebe a lista atualizada e os ovos que chocaram.
public class OvosActivity extends Activity {
    private static final int TAMANHO_FOTO_TOAST_DP = 120;
    private static final int MAX_OVOS = 9;

    private final List<Ovo> ovos = new ArrayList<>();
    private AdapterOvos adapterOvos;
    private TextView txtTotal;
    private MediaPlayer mediaPlayer;
    private Location localizacaoAtual;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ovos);

        txtTotal = (TextView) findViewById(R.id.txtOvosTotal);
        ListView listView = (ListView) findViewById(R.id.listaOvos);

        Intent it = getIntent();
        localizacaoAtual = it.getParcelableExtra("location");

        adapterOvos = new AdapterOvos(ovos, this);
        listView.setAdapter(adapterOvos);

        mediaPlayer = MediaPlayer.create(getBaseContext(), R.raw.tema_menu);
        if (mediaPlayer != null) mediaPlayer.setLooping(true);

        carregarOvos();
    }

    private void carregarOvos() {
        if (!RedeUtil.temInternet(this)) {
            txtTotal.setText("Ovos: sem conexão");
            Toast.makeText(this, "Sem conexão. Conecte-se para ver e chocar seus ovos "
                    + "(a distância caminhada continua guardada).", Toast.LENGTH_LONG).show();
            return;
        }

        txtTotal.setText("Ovos: carregando...");
        ControladoraFachadaSingleton.getInstance().sincronizarOvos(localizacaoAtual,
                new ControladoraFachadaSingleton.AoTerminarOvos() {
                    @Override
                    public void sucesso(RespostaOvos resposta) {
                        if (isFinishing()) return;
                        ovos.clear();
                        ovos.addAll(resposta.getOvos());
                        adapterOvos.setKmParaChocar(resposta.getKmParaChocar());
                        adapterOvos.notifyDataSetChanged();
                        txtTotal.setText("Ovos: " + ovos.size() + "/" + MAX_OVOS);
                        exibirChocados(resposta.getChocados());
                    }

                    @Override
                    public void falha(int codigoHttp, String mensagem) {
                        if (isFinishing()) return;
                        txtTotal.setText("Ovos: indisponível");
                        Toast.makeText(OvosActivity.this, codigoHttp == 0
                                        ? "Sem conexão com o servidor. A distância caminhada continua guardada."
                                        : "Não foi possível carregar seus ovos. Tente novamente.",
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    @Override
    protected void onStart() {
        super.onStart();
        try {
            if (mediaPlayer != null && !mediaPlayer.isPlaying()) {
                mediaPlayer.start();
            }
        } catch (Exception e) {
            Log.e("OVOS", "ERRO: " + e.getMessage());
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        try {
            if (mediaPlayer != null && mediaPlayer.isPlaying()) {
                mediaPlayer.pause();
            }
        } catch (Exception e) {
            Log.e("OVOS", "ERRO: " + e.getMessage());
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        try {
            if (mediaPlayer != null) {
                mediaPlayer.release();
                mediaPlayer = null;
            }
        } catch (Exception e) {
            Log.e("OVOS", "ERRO: " + e.getMessage());
        }
    }

    public void clickVoltar(View v) {
        finish();
    }

    // Toast com os animais que acabaram de chocar. Os layouts têm 1, 2 ou 3 fotos:
    // com mais de 3 ovos de uma vez, mostra as 3 primeiras fotos e todos os nomes.
    private void exibirChocados(List<Animal> animaisChocados) {
        int qtd = animaisChocados.size();
        if (qtd == 0) return;

        int layoutId, raizId;
        if (qtd == 1) { layoutId = R.layout.toast_pkmn_chocado; raizId = R.id.toast_pkmn_chocado; }
        else if (qtd == 2) { layoutId = R.layout.toast_pkmn_chocado2; raizId = R.id.toast_pkmn_chocado2; }
        else { layoutId = R.layout.toast_pkmn_chocado3; raizId = R.id.toast_pkmn_chocado3; }

        View layout = getLayoutInflater().inflate(layoutId, (ViewGroup) findViewById(raizId));

        StringBuilder nomes = new StringBuilder();
        for (int i = 0; i < qtd; i++) {
            if (i > 0) nomes.append(i == qtd - 1 ? " e " : ", ");
            nomes.append(animaisChocados.get(i).getNomePopular());
        }
        TextView txt = (TextView) layout.findViewById(R.id.txtPokemon);
        txt.setText("Oba! " + nomes + (qtd == 1 ? " foi chocado!" : " foram chocados!")
                + " (+" + (100 * qtd) + " XP)");

        int[] idsFotos = {R.id.imgPokemon, R.id.imgPokemon2, R.id.imgPokemon3};
        int ladoPx = (int) ViewUnitsUtil.convertDpToPixel(TAMANHO_FOTO_TOAST_DP);
        for (int i = 0; i < Math.min(qtd, 3); i++) {
            ImageView foto = (ImageView) layout.findViewById(idsFotos[i]);
            foto.setImageDrawable(null); // tira o placeholder do layout até a foto baixar
            ImagemRemotaUtil.carregarImagem(foto, animaisChocados.get(i).getFotoUrl(), ladoPx, null);
        }

        Toast toastChocado = new Toast(getApplicationContext());
        toastChocado.setGravity(Gravity.CENTER_VERTICAL, 0, 100);
        toastChocado.setDuration(Toast.LENGTH_LONG);
        toastChocado.setView(layout);
        toastChocado.show();
    }
}
