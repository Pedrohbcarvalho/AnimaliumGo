package teste.lucasvegi.pokemongooffline.View;

import android.app.Activity;
import android.bluetooth.BluetoothDevice;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.List;

import teste.lucasvegi.pokemongooffline.R;
import teste.lucasvegi.pokemongooffline.Util.BitmapUtil;
import teste.lucasvegi.pokemongooffline.Util.ViewUnitsUtil;

// Lista de aparelhos próximos para a troca por Bluetooth.
// O ícone tem tamanho fixo (48dp, no layout) e é decodificado já reduzido, uma vez só: a imagem
// original (male_profile.png) tem 936x936 px e, em wrap_content, ocupava a tela inteira.
public class AdapterTroca extends BaseAdapter {

    private static final int LADO_ICONE_DP = 48;
    private static Bitmap iconeJogador;

    private final List<BluetoothDevice> devices;
    private final Activity activity;

    public AdapterTroca(List<BluetoothDevice> devices, Activity activity) {
        this.devices = devices;
        this.activity = activity;
    }

    @Override
    public int getCount() { return devices.size(); }

    @Override
    public Object getItem(int position) { return devices.get(position); }

    @Override
    public long getItemId(int position) { return position; }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View view = convertView != null ? convertView
                : activity.getLayoutInflater().inflate(R.layout.lista_troca_personalizada, parent, false);

        BluetoothDevice dev = devices.get(position);
        TextView nome = (TextView) view.findViewById(R.id.troca_deviceName);
        nome.setText(dev.getName() != null ? dev.getName() : dev.getAddress());

        ImageView foto = (ImageView) view.findViewById(R.id.troca_userImg);
        foto.setImageBitmap(icone());
        return view;
    }

    // Decodifica o ícone com amostragem (só o tamanho necessário) e reaproveita nas linhas
    private Bitmap icone() {
        if (iconeJogador == null) {
            int lado = (int) ViewUnitsUtil.convertDpToPixel(LADO_ICONE_DP);
            BitmapFactory.Options opcoes = new BitmapFactory.Options();
            opcoes.inJustDecodeBounds = true;
            BitmapFactory.decodeResource(activity.getResources(), R.drawable.male_profile, opcoes);
            opcoes.inSampleSize = BitmapUtil.calcularSampleSize(opcoes.outWidth, opcoes.outHeight, lado, lado);
            opcoes.inJustDecodeBounds = false;
            iconeJogador = BitmapFactory.decodeResource(activity.getResources(), R.drawable.male_profile, opcoes);
        }
        return iconeJogador;
    }
}
