package labd2m.ufv.animaliumgo.Controller;

import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.content.Context;
import android.content.DialogInterface;
import android.database.Cursor;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.ProgressBar;
import android.widget.Toast;

import java.util.List;
import java.util.Map;

import labd2m.ufv.animaliumgo.Model.ControladoraFachadaSingleton;
import labd2m.ufv.animaliumgo.Model.Pokemon;
import labd2m.ufv.animaliumgo.Model.PokemonCapturado;
import labd2m.ufv.animaliumgo.Model.SincronizadorVgi;
import labd2m.ufv.animaliumgo.Model.RetrofitClient;
import labd2m.ufv.animaliumgo.Model.Usuario;
import labd2m.ufv.animaliumgo.Util.LinksUtil;
import labd2m.ufv.animaliumgo.Util.RedeUtil;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import labd2m.ufv.animaliumgo.R;
import labd2m.ufv.animaliumgo.Util.BancoDadosSingleton;


public class PerfilActivity extends Activity {

    private ProgressBar progressBar;
    private int progressStatus = 0;
    private int xpMaxBar = 0;
    private String xpNumber = "";

    public final static int PERFIL_TROCA = 1;
    public static final int REQUEST_ENABLE_BT = 402;

    private Button troca;

    // Verifica se o usuário habilitou o Bluetooth
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        try {
            super.onActivityResult(requestCode, resultCode, data);

            if (requestCode == REQUEST_ENABLE_BT) {
                if(resultCode  == RESULT_OK) {
                    Intent it = new Intent(this, TrocaListaUsuariosActivity.class);
                    startActivityForResult(it,PERFIL_TROCA);

                } else if (resultCode == RESULT_CANCELED){

                    Context context = getApplicationContext();
                    CharSequence text = "Seu Bluetooth está desligado. Ative-o para realizar a troca de espécies.";
                    int duration = Toast.LENGTH_SHORT;

                    Toast toast = Toast.makeText(context, text, duration);
                    toast.show();
                }
            }
        } catch (Exception e) {
            Log.e("PERFIL", "ERRO: " + e.getMessage());
        }

    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_perfil);

        progressBar = (ProgressBar) findViewById(R.id.progressBar);     //Referência da barra de xp

        // Mostra o progresso salvo no aparelho e, em seguida, busca o da nuvem: o servidor pode ter
        // concedido XP sem ação do app (ex.: relato VGI aprovado no painel web)
        exibirProgresso();
        ControladoraFachadaSingleton.getInstance().atualizarProgressoDaNuvem(new Runnable() {
            @Override
            public void run() {
                if (!isFinishing() && !isDestroyed()) exibirProgresso();
            }
        });

        // Obtem referências das views
        ImageView imageView = (ImageView) findViewById(R.id.imgTreinadorPerfil);
        TextView txtInicioAventura = (TextView) findViewById(R.id.txtInicioAventuraPerfil);
        TextView txtNumCapturas = (TextView) findViewById(R.id.txtNumCapturasPerfil);
        TextView txtNomeTreinador = (TextView) findViewById(R.id.txtNomeTreinadorPerfil);
        troca = (Button) findViewById(R.id.buttonTroca);

        try {
            //Define o nome do treinador
            txtNomeTreinador.setText(ControladoraFachadaSingleton.getInstance().getUsuario().getLogin());

            //Define a imagem do perfil baseando-se no sexo do usuário
            if(ControladoraFachadaSingleton.getInstance().getUsuario().getSexo().equals("M"))
                imageView.setImageResource(R.drawable.male_grande);
            else
                imageView.setImageResource(R.drawable.female_grande);

            //Define o início da aventura
            txtInicioAventura.setText(ControladoraFachadaSingleton.getInstance().getUsuario().getDtCadastro());

            //Número de espécies no Diário (vindas do servidor)
            txtNumCapturas.setText(String.valueOf(ControladoraFachadaSingleton.getInstance().getAnimaisCapturados().size()));

        }catch (Exception e){
            Log.e("PERFIL", "ERRO: " + e.getMessage());
        }
    }

    // Barra e textos de XP/nível a partir do usuário em memória (espelho do SQLite)
    private void exibirProgresso() {
        Usuario usuario = ControladoraFachadaSingleton.getInstance().getUsuario();
        if (usuario == null) return;

        progressStatus = usuario.getXp();
        xpMaxBar = ControladoraFachadaSingleton.getInstance().xpMaximo(usuario.getNivel());   // a barra termina quando o usuário sobe de nível
        progressBar.setMax(xpMaxBar);
        progressBar.setProgress(progressStatus);
        xpNumber = progressStatus + "/" + xpMaxBar;

        ((TextView) findViewById(R.id.txtXp)).setText(xpNumber);
        ((TextView) findViewById(R.id.txtNivel)).setText("Nível " + usuario.getNivel());
    }

    // Troca de espécies por Bluetooth. Precisa de internet: cada lado registra no servidor a
    // espécie que recebeu. A tela seguinte liga o Bluetooth e deixa o aparelho visível.
    public void clickTroca(View v) {
        if (BluetoothAdapter.getDefaultAdapter() == null) {
            Toast.makeText(this, "Seu aparelho não tem Bluetooth: a troca de espécies não está disponível.",
                    Toast.LENGTH_LONG).show();
            troca.setEnabled(false);
            return;
        }
        if (!RedeUtil.temInternet(this)) {
            Toast.makeText(this, "Sem conexão. A troca precisa de internet para registrar a espécie recebida.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        startActivityForResult(new Intent(this, TrocaListaUsuariosActivity.class), PERFIL_TROCA);
    }

    public void clickRegistrosVgi(View v) {
        Intent it = new Intent(this, MinhasContribuicoesVgiActivity.class);
        startActivity(it);
    }

    public void clickLogout(View v){
        try {
            Log.i("LOGOUT", "Saindo...");

            AlertDialog.Builder alerta = new AlertDialog.Builder(this);
            alerta.setTitle("SAIR");
            // Relatos VGI feitos offline ficam guardados e amarrados a este usuário
            String login = ControladoraFachadaSingleton.getInstance().getUsuario() != null
                    ? ControladoraFachadaSingleton.getInstance().getUsuario().getLogin() : null;
            int pendentes = SincronizadorVgi.contarPendentes(login);
            if (pendentes > 0) {
                alerta.setMessage("Você tem " + pendentes + (pendentes == 1 ? " relato" : " relatos")
                        + " aguardando envio. Eles serão enviados quando você entrar novamente neste aparelho.\n\n"
                        + "Deseja finalizar essa sessão?");
            } else {
                alerta.setMessage("Deseja finalizar essa sessão?");
            }

            //Configura ação para confirmação positiva
            alerta.setPositiveButton("Sim", new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    ControladoraFachadaSingleton.getInstance().logoutUser();
                    setResult(MapActivity.MENU_PERFIL);

                    finish();
                }
            });

            //Configura ação para negação da ação
            alerta.setNegativeButton("Não", new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    dialog.cancel();
                }
            });

            //Exibe janela de confirmação
            alerta.show();

        }catch (Exception e){
            Log.e("LOGOUT", "ERRO: " + e.getMessage());
        }

    }

    public void clickPoliticaPrivacidade(View v) {
        LinksUtil.abrir(this, LinksUtil.PRIVACIDADE);
    }

    // Exclusão da conta (exigência da Google Play). Igual ao site: o jogador digita EXCLUIR para confirmar.
    public void clickExcluirConta(View v) {
        if (!RedeUtil.temInternet(this)) {
            Toast.makeText(this, "Sem conexão. A exclusão da conta precisa de internet.", Toast.LENGTH_LONG).show();
            return;
        }

        final EditText confirmacao = new EditText(this);
        confirmacao.setHint("Digite EXCLUIR");
        confirmacao.setSingleLine(true);

        final AlertDialog dialogo = new AlertDialog.Builder(this)
                .setTitle("Excluir minha conta")
                .setMessage("Isto apaga para sempre a sua conta e tudo o que está nela: espécies catalogadas, "
                        + "ovos, XP e todos os seus relatos VGI, com as fotos. Não dá para desfazer.\n\n"
                        + "Para confirmar, digite EXCLUIR.")
                .setView(confirmacao)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Excluir", null)
                .create();

        // O botão só age com a palavra certa (o diálogo não fecha se estiver errada)
        dialogo.setOnShowListener(d -> dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b -> {
            if (!"EXCLUIR".equals(confirmacao.getText().toString().trim())) {
                confirmacao.setError("Digite EXCLUIR, em maiúsculas");
                return;
            }
            dialogo.dismiss();
            excluirConta();
        }));
        dialogo.show();
    }

    private void excluirConta() {
        final String login = ControladoraFachadaSingleton.getInstance().getUsuario() != null
                ? ControladoraFachadaSingleton.getInstance().getUsuario().getLogin() : null;
        final Toast aguarde = Toast.makeText(this, "Excluindo a conta...", Toast.LENGTH_LONG);
        aguarde.show();

        RetrofitClient.getApi().excluirMinhaConta().enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                aguarde.cancel();
                if (response.isSuccessful()) {
                    ControladoraFachadaSingleton.getInstance().apagarDadosLocais(login);
                    Toast.makeText(PerfilActivity.this, "Sua conta foi excluída.", Toast.LENGTH_LONG).show();
                    // Mesmo caminho do logout: o mapa fecha e abre o login
                    setResult(MapActivity.MENU_PERFIL);
                    finish();
                } else {
                    Log.e("EXCLUIR_CONTA", "Servidor recusou a exclusão: HTTP " + response.code());
                    Toast.makeText(PerfilActivity.this, "Não foi possível excluir a conta agora. Tente de novo mais tarde.",
                            Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                aguarde.cancel();
                Log.e("EXCLUIR_CONTA", "Sem resposta do servidor: " + t.getMessage());
                Toast.makeText(PerfilActivity.this, "Sem resposta do servidor. Nada foi excluído; tente de novo.",
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    public void clickVoltar(View v){
        finish();
    }
}
