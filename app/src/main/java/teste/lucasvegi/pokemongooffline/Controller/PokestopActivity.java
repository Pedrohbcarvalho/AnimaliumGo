package teste.lucasvegi.pokemongooffline.Controller;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Calendar;
import java.util.Date;

import teste.lucasvegi.pokemongooffline.Model.ControladoraFachadaSingleton;
import teste.lucasvegi.pokemongooffline.Model.InteracaoPokestop;
import teste.lucasvegi.pokemongooffline.Model.Ovo;
import teste.lucasvegi.pokemongooffline.Model.Pokestop;
import teste.lucasvegi.pokemongooffline.R;
import teste.lucasvegi.pokemongooffline.Util.BancoDadosSingleton;
import teste.lucasvegi.pokemongooffline.Util.MyApp;
import teste.lucasvegi.pokemongooffline.Util.ViewUnitsUtil;

public class PokestopActivity extends Activity {
    private TextView placeName;
    private TextView placeInfo;
    private ImageView imgPokestopIcon;
    private Date tempoPkstop;
    private Pokestop Pkstp;
    private boolean Pegou = false;
    public String Portuga;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_pokestop);

        placeName = (TextView) findViewById(R.id.placeName);
        placeInfo = (TextView) findViewById(R.id.placeInfo);
        imgPokestopIcon = (ImageView) findViewById(R.id.imgPokestopIcon);
        //ContentValues valores = new ContentValues();
        //BancoDadosSingleton.getInstance().inserir("Pokestop",valores);
        Intent it = getIntent();
        Pokestop pokestop = (Pokestop) it.getSerializableExtra("pokestop");
        byte[] byteArray = it.getByteArrayExtra("foto");
        Pkstp = pokestop;
        Cursor cTradutor = BancoDadosSingleton.getInstance().buscar("traducao trad",
                new String[]{"trad.portugues portugues"},
                "trad.ingles = '" + pokestop.getDescri() + "'",
                "");
        if (cTradutor.getCount()>0) {
            while (cTradutor.moveToNext()) {
                int coluna = cTradutor.getColumnIndex("portugues");
                Portuga = cTradutor.getString(coluna);
            }
        } else {
            Portuga = " ";
        }
        placeName.setText(pokestop.getNome());
        placeInfo.setText(Portuga);
        if(byteArray != null)
            imgPokestopIcon.setImageBitmap(BitmapFactory.decodeByteArray(byteArray, 0, byteArray.length));
        tempoPkstop = pokestop.getUltimoAcesso();
        cTradutor.close();
    }

    public void clickReturnBtn(View btnReturn){
        Intent it = new Intent(this, MapActivity.class);
        it.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
        it.putExtra("tempo", tempoPkstop);
        it.putExtra("pokestop", Pkstp);
        startActivity(it);
        finish();
    }

    @Override
    public void onBackPressed() {
        Intent it = new Intent(this, MapActivity.class);
        it.putExtra("tempo", tempoPkstop);
        it.putExtra("pokestop", Pkstp);
        it.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
        startActivity(it);
        finish();
    }

    // Distância do toast até a base da tela: acima do botão voltar e abaixo do círculo do UFVStop
    private static final int TOAST_MARGEM_INFERIOR_DP = 120;

    public void PegaOvo(View view) {
        Pegou = false;
        Date TempoAtual = Calendar.getInstance().getTime();

        InteracaoPokestop inter = ControladoraFachadaSingleton.getInstance().getUltimaInteracao(Pkstp);

        if(inter.getUltimoAcesso() == null){
            ControladoraFachadaSingleton.getInstance().interagePokestop(Pkstp, TempoAtual);
            Pegou = true;
        }
        else{
            long diffMs = TempoAtual.getTime() - inter.getUltimoAcesso().getTime();
            if(diffMs >= ControladoraFachadaSingleton.COOLDOWN_POKESTOP_MS){

                ControladoraFachadaSingleton.getInstance().interagePokestop(Pkstp, TempoAtual);

                //Pega o ovo
                Pegou = true;
            }
            else{
                // Arredonda para cima para nunca exibir "0 segundos" enquanto ainda há espera
                long segundosRestantes = (ControladoraFachadaSingleton.COOLDOWN_POKESTOP_MS - diffMs + 999) / 1000;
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

