package teste.lucasvegi.pokemongooffline.View;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.List;

import teste.lucasvegi.pokemongooffline.Model.Animal;
import teste.lucasvegi.pokemongooffline.R;
import teste.lucasvegi.pokemongooffline.Util.ImagemRemotaUtil;
import teste.lucasvegi.pokemongooffline.Util.ViewUnitsUtil;

// Espécies do Diário que o jogador pode oferecer na troca (quem oferece continua com a espécie).
public class AdapterTrocaPokemonsList extends BaseAdapter {

    private static final int LADO_FOTO_DP = 55;

    private final List<Animal> especies;
    private final Activity act;
    private boolean areAllEnabled = true;
    private int selected = -1;

    public AdapterTrocaPokemonsList(List<Animal> especies, Activity act) {
        this.especies = especies;
        this.act = act;
    }

    @Override
    public int getCount() { return especies.size(); }

    @Override
    public Object getItem(int position) { return especies.get(position); }

    @Override
    public long getItemId(int position) { return especies.get(position).getId(); }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View view = convertView != null ? convertView
                : act.getLayoutInflater().inflate(R.layout.lista_pokedex_personalizada_trocas, parent, false);

        Animal especie = especies.get(position);

        ((TextView) view.findViewById(R.id.txtNomePokemonPokedex)).setText(especie.getNomePopular());
        // Quantidade e número não se aplicam às espécies
        view.findViewById(R.id.txtNumeroPossuidosPokedex).setVisibility(View.GONE);
        view.findViewById(R.id.txtNumeroPokemonPokedex).setVisibility(View.GONE);

        ImageView foto = (ImageView) view.findViewById(R.id.imagemPokemonPokedex);
        foto.setImageDrawable(null);
        int lado = (int) ViewUnitsUtil.convertDpToPixel(LADO_FOTO_DP);
        ImagemRemotaUtil.carregarImagem(foto, especie.getFotoUrl(), lado, null);

        view.setAlpha(position == selected ? 0.5f : 1f);
        return view;
    }

    @Override
    public boolean areAllItemsEnabled() { return areAllEnabled; }

    @Override
    public boolean isEnabled(int position) {
        return (position != selected) && areAllItemsEnabled();
    }

    public void setAreAllEnabled(boolean areAllEnabled) { this.areAllEnabled = areAllEnabled; }

    public void setSelected(int selected) { this.selected = selected; }
}
