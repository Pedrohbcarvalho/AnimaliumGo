package teste.lucasvegi.pokemongooffline.Controller;

import android.app.Activity;
import android.bluetooth.BluetoothSocket;
import android.content.Context;
import android.location.Location;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import teste.lucasvegi.pokemongooffline.Model.Animal;
import teste.lucasvegi.pokemongooffline.Model.ControladoraFachadaSingleton;
import teste.lucasvegi.pokemongooffline.Model.DadosDoJogo;
import teste.lucasvegi.pokemongooffline.Model.PerfilUsuario;
import teste.lucasvegi.pokemongooffline.Model.RetrofitClient;
import teste.lucasvegi.pokemongooffline.R;
import teste.lucasvegi.pokemongooffline.Util.ImagemRemotaUtil;
import teste.lucasvegi.pokemongooffline.Util.MyApp;
import teste.lucasvegi.pokemongooffline.Util.RedeUtil;
import teste.lucasvegi.pokemongooffline.Util.ViewUnitsUtil;
import teste.lucasvegi.pokemongooffline.View.AdapterTrocaPokemonsList;

// Troca de espécies do Diário entre dois jogadores conectados por Bluetooth.
// Quem oferece CONTINUA com a espécie (o Diário é um catálogo). Quando os dois aceitam, cada
// celular registra no servidor a espécie que recebeu (POST /api/capturas, origem "troca");
// o servidor só aceita se o parceiro realmente tiver a espécie. Logs: tag TROCA.
//
// Protocolo (texto, uma mensagem por linha):
//   OLA <idUsuario>     identifica o jogador no servidor (enviado ao conectar)
//   OFERTA <idAnimal>   espécie oferecida (trocar a oferta desfaz os "aceito")
//   ACEITO / RECUSO
public class TrocaListaPokemonActivity extends Activity implements AdapterView.OnItemClickListener {

    private static final String TAG = "TROCA";
    private static final int LADO_FOTO_DP = 80;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private ConnectedThread connectedThread;

    private final List<Animal> minhasEspecies = new ArrayList<>();
    private AdapterTrocaPokemonsList adapterEspecies;

    private String meuId;
    private String idParceiro;
    private Animal ofertado;
    private Animal recebido;
    private boolean euAceitei = false;
    private boolean outroAceitou = false;
    private boolean trocaConcluida = false;

    private Button aceitar;
    private Button rejeitar;
    private ImageView imgEuAceitei;
    private ImageView imgOutroAceitou;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_troca_lista_pokemons);

        aceitar = (Button) findViewById(R.id.botaoAceitar);
        rejeitar = (Button) findViewById(R.id.botaoRejeitar);
        imgEuAceitei = (ImageView) findViewById(R.id.euAceitei);
        imgOutroAceitou = (ImageView) findViewById(R.id.outroAceitou);
        rejeitar.setEnabled(false);

        minhasEspecies.addAll(ControladoraFachadaSingleton.getInstance().getAnimaisCapturados());
        adapterEspecies = new AdapterTrocaPokemonsList(minhasEspecies, this);
        ListView listView = (ListView) findViewById(R.id.listaTrocaPokemons);
        listView.setAdapter(adapterEspecies);
        listView.setOnItemClickListener(this);

        if (minhasEspecies.isEmpty()) {
            Toast.makeText(this, "Seu Diário ainda não tem espécies para oferecer.", Toast.LENGTH_LONG).show();
        }

        BluetoothSocket socket = MyApp.getBluetoothSocket();
        if (socket == null) {
            Toast.makeText(this, "A conexão com o outro jogador foi perdida.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        connectedThread = new ConnectedThread(socket);
        connectedThread.start();

        identificarJogador();
    }

    // Busca o id do jogador no servidor (o mesmo usado nas catalogações) e se apresenta ao outro
    private void identificarJogador() {
        PerfilUsuario perfil = ControladoraFachadaSingleton.getInstance().getPerfilUsuario();
        if (perfil != null && perfil.getId() != null) {
            meuId = perfil.getId();
            enviar("OLA " + meuId);
            return;
        }
        RetrofitClient.getApi().getMeuPerfil().enqueue(new Callback<PerfilUsuario>() {
            @Override
            public void onResponse(Call<PerfilUsuario> call, Response<PerfilUsuario> response) {
                if (response.isSuccessful() && response.body() != null) {
                    ControladoraFachadaSingleton.getInstance().setPerfilUsuario(response.body());
                    meuId = response.body().getId();
                    enviar("OLA " + meuId);
                } else {
                    avisar("Não foi possível identificar seu perfil no servidor.");
                }
            }

            @Override
            public void onFailure(Call<PerfilUsuario> call, Throwable t) {
                avisar("Sem conexão: a troca precisa de internet para registrar a espécie.");
            }
        });
    }

    @Override
    public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
        ofertado = minhasEspecies.get(position);
        mostrarFoto(R.id.meu_pokemon_selecionado, ofertado);
        adapterEspecies.setSelected(position);
        adapterEspecies.notifyDataSetChanged();

        enviar("OFERTA " + ofertado.getId());
        desfazerAceites(false);
    }

    public void aceitarTroca(View v) {
        if (ofertado == null) {
            avisar("Escolha uma espécie do seu Diário para oferecer.");
            return;
        }
        if (recebido == null) {
            avisar("Espere o outro jogador oferecer uma espécie.");
            return;
        }
        if (idParceiro == null) {
            avisar("Aguardando a identificação do outro jogador...");
            return;
        }

        euAceitei = true;
        aceitar.setEnabled(false);
        rejeitar.setEnabled(true);
        adapterEspecies.setAreAllEnabled(false);
        imgEuAceitei.setImageResource(android.R.drawable.checkbox_on_background);
        enviar("ACEITO");

        if (outroAceitou) concluirTroca();
    }

    public void rejeitarTroca(View v) {
        desfazerAceites(true);
    }

    private void desfazerAceites(boolean avisarOutro) {
        euAceitei = false;
        outroAceitou = false;
        aceitar.setEnabled(true);
        rejeitar.setEnabled(false);
        imgEuAceitei.setImageResource(android.R.drawable.checkbox_off_background);
        imgOutroAceitou.setImageResource(android.R.drawable.checkbox_off_background);
        adapterEspecies.setAreAllEnabled(true);
        adapterEspecies.notifyDataSetChanged();
        if (avisarOutro) enviar("RECUSO");
    }

    // Os dois aceitaram: registra no servidor a espécie RECEBIDA (a oferecida continua no Diário)
    private void concluirTroca() {
        if (trocaConcluida) return;
        if (!RedeUtil.temInternet(this)) {
            avisar("Sem conexão: conecte-se para concluir a troca.");
            desfazerAceites(true);
            return;
        }
        trocaConcluida = true;
        aceitar.setEnabled(false);
        rejeitar.setEnabled(false);

        Location local = ultimaLocalizacao();
        ControladoraFachadaSingleton.getInstance().registrarTroca(recebido, idParceiro,
                local != null ? local.getLatitude() : 0, local != null ? local.getLongitude() : 0,
                new ControladoraFachadaSingleton.AoRegistrarTroca() {
                    @Override
                    public void sucesso() {
                        avisar("Troca concluída! " + recebido.getNomePopular() + " entrou no seu Diário.");
                        finish();
                    }

                    @Override
                    public void falha(String motivo) {
                        trocaConcluida = false;
                        avisar("A troca não foi registrada: " + motivo);
                        desfazerAceites(true);
                    }
                });
    }

    private Location ultimaLocalizacao() {
        try {
            LocationManager lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
            Location gps = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER);
            return gps != null ? gps : lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
        } catch (SecurityException | IllegalArgumentException e) {
            return null; // sem permissão ou sem provedor: a troca não depende do local
        }
    }

    private void processarMensagem(String msg) {
        Log.d(TAG, "Recebido: " + msg);
        String[] partes = msg.trim().split(" ", 2);

        switch (partes[0]) {
            case "OLA":
                if (partes.length > 1) idParceiro = partes[1].trim();
                break;

            case "OFERTA":
                if (partes.length < 2) return;
                recebido = especiePorId(Integer.parseInt(partes[1].trim()));
                mostrarFoto(R.id.outro_pokemon_selecionado, recebido);
                if (ControladoraFachadaSingleton.getInstance().isAnimalCapturado(recebido.getId())) {
                    avisar("O outro jogador ofereceu " + recebido.getNomePopular() + ", que você já tem no Diário.");
                } else {
                    avisar("O outro jogador ofereceu " + recebido.getNomePopular() + ".");
                }
                desfazerAceites(false);
                break;

            case "ACEITO":
                outroAceitou = true;
                imgOutroAceitou.setImageResource(android.R.drawable.checkbox_on_background);
                if (euAceitei) concluirTroca();
                break;

            case "RECUSO":
                desfazerAceites(false);
                break;
        }
    }

    // Espécie recebida pelo id, a partir das espécies guardadas no aparelho
    private Animal especiePorId(int idAnimal) {
        for (Animal a : DadosDoJogo.getInstance().getAnimais()) {
            if (a.getId() == idAnimal) return a;
        }
        Animal desconhecido = new Animal();
        desconhecido.setId(idAnimal);
        desconhecido.setNomePopular("Espécie #" + idAnimal);
        return desconhecido;
    }

    private void mostrarFoto(int idImagem, Animal especie) {
        ImageView img = (ImageView) findViewById(idImagem);
        img.setImageDrawable(null);
        int lado = (int) ViewUnitsUtil.convertDpToPixel(LADO_FOTO_DP);
        ImagemRemotaUtil.carregarImagem(img, especie.getFotoUrl(), lado, null);
    }

    private void avisar(String texto) {
        Toast.makeText(MyApp.getAppContext(), texto, Toast.LENGTH_LONG).show();
    }

    private void enviar(String mensagem) {
        if (connectedThread != null) connectedThread.escrever(mensagem);
    }

    public void clickVoltar(View v) {
        finish();
    }

    @Override
    protected void onDestroy() {
        if (connectedThread != null) connectedThread.cancelar();
        MyApp.setBluetoothSocket(null);
        super.onDestroy();
    }

    // Lê e escreve mensagens de texto, uma por linha, no socket Bluetooth
    private class ConnectedThread extends Thread {
        private final BluetoothSocket socket;
        private BufferedReader entrada;
        private OutputStream saida;

        ConnectedThread(BluetoothSocket socket) {
            this.socket = socket;
            try {
                entrada = new BufferedReader(new InputStreamReader(socket.getInputStream(), Charset.forName("UTF-8")));
                saida = socket.getOutputStream();
            } catch (IOException e) {
                Log.e(TAG, "Erro ao abrir a conexão", e);
            }
        }

        public void run() {
            if (entrada == null) return;
            try {
                String linha;
                while ((linha = entrada.readLine()) != null) {
                    final String mensagem = linha;
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            if (!isFinishing()) processarMensagem(mensagem);
                        }
                    });
                }
            } catch (IOException e) {
                Log.d(TAG, "Conexão encerrada: " + e.getMessage());
            }
            ui.post(new Runnable() {
                @Override
                public void run() {
                    if (!isFinishing() && !trocaConcluida) {
                        avisar("A conexão com o outro jogador foi encerrada.");
                        finish();
                    }
                }
            });
        }

        // Escrita fora da UI thread (o socket pode bloquear)
        void escrever(final String mensagem) {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        synchronized (ConnectedThread.this) {
                            if (saida == null) return;
                            saida.write((mensagem + "\n").getBytes(Charset.forName("UTF-8")));
                            saida.flush();
                        }
                        Log.d(TAG, "Enviado: " + mensagem);
                    } catch (IOException e) {
                        Log.e(TAG, "Erro ao enviar: " + mensagem, e);
                    }
                }
            }).start();
        }

        void cancelar() {
            try {
                socket.close();
            } catch (IOException e) {
                Log.e(TAG, "Erro ao fechar a conexão", e);
            }
        }
    }
}
