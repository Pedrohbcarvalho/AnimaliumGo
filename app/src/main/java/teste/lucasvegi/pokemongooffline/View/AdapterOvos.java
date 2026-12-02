package teste.lucasvegi.pokemongooffline.View;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.Locale;

import teste.lucasvegi.pokemongooffline.Model.ControladoraFachadaSingleton;
import teste.lucasvegi.pokemongooffline.Model.Ovo;
import teste.lucasvegi.pokemongooffline.R;

// Lista de ovos. A cor do ovo só escolhe o desenho: todos chocam com a mesma distância.
public class AdapterOvos extends BaseAdapter {

    private final List<Ovo> ovos;
    private final Activity act;
    private double kmParaChocar = 3;

    public AdapterOvos(List<Ovo> ovos, Activity act) {
        this.ovos = ovos;
        this.act = act;
    }

    public void setKmParaChocar(double km) {
        if (km > 0) this.kmParaChocar = km;
    }

    @Override
    public int getCount() { return ovos.size(); }

    @Override
    public Ovo getItem(int position) { return ovos.get(position); }

    @Override
    public long getItemId(int position) { return ovos.get(position).getIdOvo(); }

    // Desenho do ovo (ou da incubadora) pela cor sorteada pelo servidor
    private static int desenho(String cor, boolean incubado) {
        switch (cor) {
            case "laranja": return incubado ? R.drawable.incubadora_laranja : R.drawable.ovo_laranja;
            case "azul": return incubado ? R.drawable.incubadora_azul : R.drawable.ovo_azul;
            case "vermelho": return incubado ? R.drawable.incubadora_vermelha : R.drawable.ovo_vermelho;
            default: return incubado ? R.drawable.incubadora_verde : R.drawable.ovo_verde;
        }
    }

    @Override
    public View getView(final int position, View convertView, ViewGroup parent) {
        View view = convertView != null ? convertView
                : act.getLayoutInflater().inflate(R.layout.lista_ovos_personalizada, parent, false);

        final ImageView imagem = (ImageView) view.findViewById(R.id.imagemOvoOvos);
        final TextView kmAndou = (TextView) view.findViewById(R.id.kmAndou);
        final Button incubar = (Button) view.findViewById(R.id.botaoIncubar);

        final Ovo ovo = ovos.get(position);
        imagem.setImageResource(desenho(ovo.getCor(), ovo.isIncubado()));

        if (ovo.isIncubado()) {
            kmAndou.setText(String.format(Locale.getDefault(), "%.2f/%s km",
                    ovo.getKmAndado(), formatarKm(kmParaChocar)));
            incubar.setEnabled(false);
            incubar.setOnClickListener(null);
            return view;
        }

        kmAndou.setText(formatarKm(kmParaChocar) + " km");
        incubar.setEnabled(true);
        incubar.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                incubar.setEnabled(false); // evita dois pedidos para o mesmo ovo
                ControladoraFachadaSingleton.getInstance().incubarOvo(ovo.getIdOvo(),
                        new ControladoraFachadaSingleton.AoTerminarOvo() {
                            @Override
                            public void sucesso(Ovo atualizado) {
                                ovo.setIncubado(true);
                                notifyDataSetChanged();
                            }

                            @Override
                            public void falha(int codigoHttp, String mensagem) {
                                incubar.setEnabled(true);
                                String aviso = codigoHttp == 409 ? "Suas incubadoras estão ocupadas."
                                        : codigoHttp == 0 ? "Sem conexão. Tente incubar de novo."
                                        : "Não foi possível incubar o ovo.";
                                Toast.makeText(act, aviso, Toast.LENGTH_LONG).show();
                            }
                        });
            }
        });
        return view;
    }

    // 3.0 -> "3"; 2.5 -> "2.5"
    private static String formatarKm(double km) {
        return km == Math.rint(km) ? String.valueOf((long) km) : String.valueOf(km);
    }
}
