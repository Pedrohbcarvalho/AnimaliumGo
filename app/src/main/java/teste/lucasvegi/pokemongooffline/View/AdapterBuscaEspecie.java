package teste.lucasvegi.pokemongooffline.View;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ImageView;

import java.util.List;
import java.util.Map;

import teste.lucasvegi.pokemongooffline.Model.Animal;
import teste.lucasvegi.pokemongooffline.R;
import teste.lucasvegi.pokemongooffline.Util.ImagemRemotaUtil;
import teste.lucasvegi.pokemongooffline.Util.ViewUnitsUtil;

// Dropdown da busca de espécie do VGI: miniatura da foto à esquerda do nome.
// Os itens continuam sendo os rótulos (String), então o filtro padrão do ArrayAdapter
// (em thread de fundo) segue funcionando; a foto vem do animal ligado a cada rótulo.
public class AdapterBuscaEspecie extends ArrayAdapter<String> {

    // ImageView tem 40dp: decodifica pequena, não no tamanho da tela
    private static final int TAMANHO_MINIATURA_DP = 40;

    private final Map<String, Animal> animalPorRotulo;
    private final int ladoPx;

    public AdapterBuscaEspecie(Context context, List<String> rotulos, Map<String, Animal> animalPorRotulo) {
        super(context, R.layout.item_busca_especie, R.id.txtNomeEspecie, rotulos);
        this.animalPorRotulo = animalPorRotulo;
        this.ladoPx = (int) ViewUnitsUtil.convertDpToPixel(TAMANHO_MINIATURA_DP);
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View linha = super.getView(position, convertView, parent); // preenche o nome

        ImageView foto = linha.findViewById(R.id.imgEspecie);
        if (convertView == null) foto.setClipToOutline(true); // cantos arredondados do fundo

        // Linha reciclada: mostra o placeholder até a foto desta espécie chegar.
        // A URL fica na tag da view, então um download atrasado não pinta a linha errada.
        foto.setImageResource(R.drawable.ic_pets);
        Animal animal = animalPorRotulo.get(getItem(position));
        ImagemRemotaUtil.carregarImagem(foto, animal != null ? animal.getFotoUrl() : null, ladoPx, null);
        return linha;
    }
}
