package teste.lucasvegi.pokemongooffline.Model;

import android.content.ContentValues;
import android.database.Cursor;
import android.util.Log;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import teste.lucasvegi.pokemongooffline.Util.BancoDadosSingleton;

// Dados usados pelo sorteio local (SorteioDeAparicoes): espécies com suas zonas de habitat,
// eventos e relatos VGI aprovados. Ficam em memória e também no SQLite (tabela dados_jogo),
// para o sorteio funcionar mesmo sem internet. Logs: tag DADOS_JOGO.
//
// Fluxo: ao abrir o mapa, carregarDoBanco() traz a última versão guardada e, em seguida,
// baixarDoServidor() busca a versão atual. Cada parte é atualizada de forma independente:
// se uma rota falhar, aquela parte continua com a versão guardada.
//
// A mesma tabela guarda também a cópia do Diário de cada jogador (salvarDiario/lerDiario),
// mostrada quando o Diário é aberto sem conexão.
public final class DadosDoJogo {

    private static final String TAG = "DADOS_JOGO";

    private static final String TABELA = "dados_jogo";
    private static final String CHAVE_ANIMAIS = "animais";
    private static final String CHAVE_EVENTOS = "eventos";
    private static final String CHAVE_RELATOS = "relatos_aprovados";
    // Uma cópia do Diário por conta: duas contas no mesmo aparelho não veem o Diário uma da outra
    private static final String PREFIXO_DIARIO = "diario_";

    private static final Type TIPO_ANIMAIS = new TypeToken<List<Animal>>() {}.getType();
    private static final Type TIPO_EVENTOS = new TypeToken<List<Evento>>() {}.getType();
    private static final Type TIPO_RELATOS = new TypeToken<List<RelatoAprovado>>() {}.getType();

    private static final DadosDoJogo INSTANCE = new DadosDoJogo();

    private final Gson gson = new Gson();

    // Listas trocadas inteiras (nunca alteradas no lugar): quem lê sempre vê uma versão completa
    private volatile List<Animal> animais = new ArrayList<>();
    private volatile List<Evento> eventos = new ArrayList<>();
    private volatile List<RelatoAprovado> relatosAprovados = new ArrayList<>();

    private DadosDoJogo() {
    }

    public static DadosDoJogo getInstance() {
        return INSTANCE;
    }

    public List<Animal> getAnimais() { return animais; }
    public List<Evento> getEventos() { return eventos; }
    public List<RelatoAprovado> getRelatosAprovados() { return relatosAprovados; }

    // Sem espécies não há o que sortear (eventos e relatos sozinhos não bastam)
    public boolean temDados() {
        return !animais.isEmpty();
    }

    // Espécie do catálogo guardado (ficha da espécie sem conexão). null se não estiver nele.
    public Animal buscarAnimal(int idAnimal) {
        if (animais.isEmpty()) carregarDoBanco();
        for (Animal a : animais) {
            if (a.getId() == idAnimal) return a;
        }
        return null;
    }

    // ---------------------------------------------------------------------------------------
    // Diário (cópia local, por conta)
    // ---------------------------------------------------------------------------------------

    public void salvarDiario(String login, List<Animal> diario) {
        if (login == null || diario == null) return;
        salvarNoBanco(PREFIXO_DIARIO + login, diario);
    }

    // null se o Diário desta conta nunca foi salvo no aparelho
    public List<Animal> lerDiario(String login) {
        if (login == null) return null;
        return lerDoBanco(PREFIXO_DIARIO + login, TIPO_ANIMAIS);
    }

    // "04/12 14:03": quando a cópia do Diário foi salva
    public String dataDoDiario(String login) {
        return dataSalva(PREFIXO_DIARIO + login);
    }

    // ---------------------------------------------------------------------------------------
    // Banco local
    // ---------------------------------------------------------------------------------------

    // Lê a última versão guardada no aparelho. Partes que nunca foram baixadas ficam vazias.
    public synchronized void carregarDoBanco() {
        List<Animal> a = lerDoBanco(CHAVE_ANIMAIS, TIPO_ANIMAIS);
        List<Evento> e = lerDoBanco(CHAVE_EVENTOS, TIPO_EVENTOS);
        List<RelatoAprovado> r = lerDoBanco(CHAVE_RELATOS, TIPO_RELATOS);
        if (a != null) animais = a;
        if (e != null) eventos = e;
        if (r != null) relatosAprovados = r;

        Log.d(TAG, "Banco local: "
                + (a != null ? animais.size() + " espécies (" + contarZonas(animais) + " zonas)" : "espécies: nenhuma guardada")
                + ", " + (e != null ? eventos.size() + " eventos" : "eventos: nenhum guardado")
                + ", " + (r != null ? relatosAprovados.size() + " relatos aprovados" : "relatos aprovados: nenhum guardado")
                + " | salvos em " + dataSalva(CHAVE_ANIMAIS));
    }

    private <T> List<T> lerDoBanco(String chave, Type tipo) {
        Cursor c = BancoDadosSingleton.getInstance().buscar(TABELA, new String[]{"json"},
                "chave = ?", new String[]{chave}, "");
        try {
            if (!c.moveToFirst()) return null;
            List<T> lista = gson.fromJson(c.getString(c.getColumnIndex("json")), tipo);
            return lista != null ? lista : new ArrayList<T>();
        } catch (JsonParseException ex) {
            Log.e(TAG, "Banco local: dados de \"" + chave + "\" corrompidos, ignorados (" + ex.getMessage() + ")");
            return null;
        } finally {
            c.close();
        }
    }

    private void salvarNoBanco(String chave, Object lista) {
        ContentValues valores = new ContentValues();
        valores.put("chave", chave);
        valores.put("json", gson.toJson(lista));
        valores.put("atualizadoEm", System.currentTimeMillis());
        BancoDadosSingleton.getInstance().salvarOuSubstituir(TABELA, valores);
    }

    // "01/12 14:03" ou "nunca"
    private String dataSalva(String chave) {
        Cursor c = BancoDadosSingleton.getInstance().buscar(TABELA, new String[]{"atualizadoEm"},
                "chave = ?", new String[]{chave}, "");
        try {
            if (!c.moveToFirst()) return "nunca";
            long ms = c.getLong(c.getColumnIndex("atualizadoEm"));
            return new SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(new Date(ms));
        } finally {
            c.close();
        }
    }

    // ---------------------------------------------------------------------------------------
    // Servidor
    // ---------------------------------------------------------------------------------------

    // SÍNCRONO: rode fora da UI thread. synchronized evita dois downloads ao mesmo tempo
    // (abertura do mapa e 1º sorteio de uma instalação nova).
    public synchronized void baixarDoServidor() {
        StringBuilder resumo = new StringBuilder("Servidor: ");

        List<Animal> a = baixar(BackendApiChamada.ANIMAIS);
        if (a != null) {
            animais = a;
            salvarNoBanco(CHAVE_ANIMAIS, a);
            resumo.append("espécies atualizadas (").append(a.size()).append(", ")
                    .append(contarZonas(a)).append(" zonas)");
        } else {
            resumo.append("espécies: FALHA, mantida a versão de ").append(dataSalva(CHAVE_ANIMAIS));
        }

        List<Evento> e = baixar(BackendApiChamada.EVENTOS);
        if (e != null) {
            eventos = e;
            salvarNoBanco(CHAVE_EVENTOS, e);
            resumo.append(" | eventos atualizados (").append(e.size()).append(")");
        } else {
            resumo.append(" | eventos: FALHA, mantida a versão de ").append(dataSalva(CHAVE_EVENTOS));
        }

        List<RelatoAprovado> r = baixar(BackendApiChamada.RELATOS);
        if (r != null) {
            relatosAprovados = r;
            salvarNoBanco(CHAVE_RELATOS, r);
            resumo.append(" | relatos aprovados atualizados (").append(r.size()).append(")");
        } else {
            resumo.append(" | relatos aprovados: FALHA, mantida a versão de ").append(dataSalva(CHAVE_RELATOS));
        }

        Log.d(TAG, resumo.toString());
    }

    private enum BackendApiChamada { ANIMAIS, EVENTOS, RELATOS }

    // null = falhou (sem conexão, erro HTTP ou resposta vazia); o motivo vai para o log
    @SuppressWarnings("unchecked")
    private <T> List<T> baixar(BackendApiChamada qual) {
        try {
            BackendApi api = RetrofitClient.getApi();
            retrofit2.Response<?> resposta;
            switch (qual) {
                case ANIMAIS: resposta = api.getAnimais().execute(); break;
                case EVENTOS: resposta = api.getEventos().execute(); break;
                default:      resposta = api.getRelatosAprovados().execute(); break;
            }
            if (!resposta.isSuccessful() || resposta.body() == null) {
                Log.e(TAG, "Servidor: " + qual + " respondeu HTTP " + resposta.code());
                return null;
            }
            return (List<T>) resposta.body();
        } catch (java.io.IOException | RuntimeException ex) {
            Log.e(TAG, "Servidor: " + qual + " sem resposta (" + ex.getMessage() + ")");
            return null;
        }
    }

    private static int contarZonas(List<Animal> lista) {
        int total = 0;
        for (Animal a : lista) total += a.getRetangulos().size();
        return total;
    }
}
