package labd2m.ufv.animaliumgo.Controller;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.BitmapFactory;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import android.window.OnBackInvokedDispatcher;

import java.util.Calendar;
import java.util.Date;

import labd2m.ufv.animaliumgo.Model.ControladoraFachadaSingleton;
import labd2m.ufv.animaliumgo.Model.InteracaoUfvstop;
import labd2m.ufv.animaliumgo.Model.Ovo;
import labd2m.ufv.animaliumgo.Model.Ufvstop;
import labd2m.ufv.animaliumgo.R;
import labd2m.ufv.animaliumgo.Util.BancoDadosSingleton;
import labd2m.ufv.animaliumgo.Util.MyApp;
import labd2m.ufv.animaliumgo.Util.ViewUnitsUtil;

public class UfvstopActivity extends Activity {
    private TextView placeName;
    private TextView placeInfo;
    private ImageView imgUfvstopIcon;
    private Date tempoUfvstop;
    private Ufvstop ufvstopAtual;
    private boolean Pegou = false;
    public String Portuga;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ufvstop);

        placeName = (TextView) findViewById(R.id.placeName);
        placeInfo = (TextView) findViewById(R.id.placeInfo);
        imgUfvstopIcon = (ImageView) findViewById(R.id.imgUfvstopIcon);
        //ContentValues valores = new ContentValues();
        //BancoDadosSingleton.getInstance().inserir("Ufvstop",valores);
        Intent it = getIntent();
        Ufvstop ufvstop = (Ufvstop) it.getSerializableExtra("ufvstop");
        byte[] byteArray = it.getByteArrayExtra("foto");
        ufvstopAtual = ufvstop;
        Cursor cTradutor = BancoDadosSingleton.getInstance().buscar("traducao trad",
                new String[]{"trad.portugues portugues"},
                "trad.ingles = ?", new String[]{String.valueOf(ufvstop.getDescri())},
                "");
        if (cTradutor.getCount()>0) {
            while (cTradutor.moveToNext()) {
                int coluna = cTradutor.getColumnIndex("portugues");
                Portuga = cTradutor.getString(coluna);
            }
        } else {
            Portuga = " ";
        }
        placeName.setText(ufvstop.getNome());
        placeInfo.setText(Portuga);
        if(byteArray != null)
            imgUfvstopIcon.setImageBitmap(BitmapFactory.decodeByteArray(byteArray, 0, byteArray.length));
        tempoUfvstop = ufvstop.getUltimoAcesso();
        cTradutor.close();

        // Android 13+: o gesto/botão voltar passa por aqui (no 16 o onBackPressed não é mais chamado)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::voltarAoMapa);
        }
    }

    public void clickReturnBtn(View btnReturn){
        voltarAoMapa();
    }

    // Android 7 a 15 (no 16, com o voltar preditivo, quem chama é o callback registrado no onCreate)
    @Override
    public void onBackPressed() {
        voltarAoMapa();
    }

    // Leva de volta ao mapa a hora da última interação, para ele atualizar o ícone do UFVStop
    private void voltarAoMapa() {
        Intent it = new Intent(this, MapActivity.class);
        it.putExtra("tempo", tempoUfvstop);
        it.putExtra("ufvstop", ufvstopAtual);
        it.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
        startActivity(it);
        finish();
    }

    // Distância do toast até a base da tela: acima do botão voltar e abaixo do círculo do UFVStop
    private static final int TOAST_MARGEM_INFERIOR_DP = 120;

    public void PegaOvo(View view) {
        Pegou = false;
        Date TempoAtual = Calendar.getInstance().getTime();

        InteracaoUfvstop inter = ControladoraFachadaSingleton.getInstance().getUltimaInteracao(ufvstopAtual);

        if(inter.getUltimoAcesso() == null){
            ControladoraFachadaSingleton.getInstance().interageUfvstop(ufvstopAtual, TempoAtual);
            Pegou = true;
        }
        else{
            long diffMs = TempoAtual.getTime() - inter.getUltimoAcesso().getTime();
            if(diffMs >= ControladoraFachadaSingleton.COOLDOWN_UFVSTOP_MS){

                ControladoraFachadaSingleton.getInstance().interageUfvstop(ufvstopAtual, TempoAtual);

                //Pega o ovo
                Pegou = true;
            }
            else{
                // Arredonda para cima para nunca exibir "0 segundos" enquanto ainda há espera
                long segundosRestantes = (ControladoraFachadaSingleton.COOLDOWN_UFVSTOP_MS - diffMs + 999) / 1000;
                mostrarToast("Espere mais " + segundosRestantes + " segundos", Toast.LENGTH_SHORT);
            }

        }

        if(Pegou) {
            // O ovo fica no servidor, ligado ao jogador; o limite de 9 ovos é checado lá
            ControladoraFachadaSingleton.getInstance().pegarOvo(new ControladoraFachadaSingleton.AoTerminarOvo() {
                @Override
                public void sucesso(Ovo ovo) {
                    mostrarToast("Você pegou um ovo!", Toast.LENGTH_LONG);
                }

                @Override
                public void falha(int codigoHttp, String mensagem) {
                    if (codigoHttp == 409) {
                        mostrarToast("Inventário de ovos está cheio!", Toast.LENGTH_LONG);
                    } else if (codigoHttp == 0) {
                        mostrarToast("Sem conexão: o ovo não foi coletado.", Toast.LENGTH_LONG);
                    } else {
                        mostrarToast("Não foi possível coletar o ovo.", Toast.LENGTH_LONG);
                    }
                }
            });
        }
    }

    // Toasts na parte de baixo (mesma região do aviso de XP), sem cobrir o nome do local no topo
    private void mostrarToast(String mensagem, int duracao) {
        Toast toast = Toast.makeText(MyApp.getAppContext(), mensagem, duracao);
        int margem = (int) ViewUnitsUtil.convertDpToPixel(TOAST_MARGEM_INFERIOR_DP);
        toast.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 0, margem);
        toast.show();
    }

}

