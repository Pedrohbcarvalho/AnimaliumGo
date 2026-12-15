package labd2m.ufv.animaliumgo.Util;

/**
 * Created by Lucas on 12/12/2016.
 */

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.util.Log;

import java.lang.reflect.Field;

import labd2m.ufv.animaliumgo.R;

public final class BancoDadosSingleton {

    protected SQLiteDatabase db;
    private final String NOME_BANCO = "pokemon_go_bd";
    private static BancoDadosSingleton INSTANCE = new BancoDadosSingleton();

    // Tabela de usuários SEM senha: a sessão é mantida pelos tokens (TokenManager).
    // Usada na criação do banco e na migração de instalações antigas (que tinham "senha").
    private static String criarTabelaUsuario(String nomeTabela) {
        return "CREATE TABLE " + nomeTabela + " (" +
                "  login TEXT PRIMARY KEY," +
                "  nome TEXT NOT NULL," +
                "  sexo TEXT NOT NULL," +
                "  foto TEXT," +
                "  dtCadastro TEXT NOT NULL," +
                "  temSessao TEXT NOT NULL," +
                "  nivel INTEGER DEFAULT 1 NOT NULL," +
                "  xp INTEGER DEFAULT 0 NOT NULL" +
                ");";
    }

    // Fila de relatos VGI feitos sem internet. Cada relato pertence a UM usuário (loginUsuario)
    // e só é enviado quando esse mesmo usuário estiver logado (com o token dele).
    private static final String SCRIPT_RELATO_PENDENTE =
            "CREATE TABLE IF NOT EXISTS relato_pendente (" +
                    "  id INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "  loginUsuario TEXT NOT NULL," +
                    "  idAnimal INTEGER NOT NULL," +
                    "  latitude REAL NOT NULL," +
                    "  longitude REAL NOT NULL," +
                    "  caminhoFoto TEXT NOT NULL," +
                    "  dtCriacao INTEGER NOT NULL" +
                    ");";

    // Dados baixados do servidor para o sorteio local (DadosDoJogo): uma linha por parte
    // ("animais", "eventos", "relatos_aprovados"), com o JSON como veio da API.
    private static final String SCRIPT_DADOS_JOGO =
            "CREATE TABLE IF NOT EXISTS dados_jogo (" +
                    "  chave TEXT PRIMARY KEY," +
                    "  json TEXT NOT NULL," +
                    "  atualizadoEm INTEGER NOT NULL" +
                    ");";

    private final String[] SCRIPT_DATABASE_CREATE = new String[] {
            "CREATE TABLE pokemon (" +
                    "  idPokemon INTEGER PRIMARY KEY," +
                    "  nome TEXT NOT NULL," +
                    "  categoria TEXT NOT NULL," +
                    "  foto INTEGER NOT NULL," +
                    "  icone INTEGER NOT NULL," +
                    "  idDoce INTEGER NOT NULL," +
                    "  idPokemonBase INTEGER ," +
                    " CONSTRAINT fk_pokemon_doce FOREIGN KEY (idDoce) REFERENCES doce (idDoce)," +    // relacionamento com Doce
                    " CONSTRAINT fk_pokemon_pokemon FOREIGN KEY (idPokemonBase) REFERENCES pokemon (idPokemon)" + //rel. evolução
                    ");",

            "CREATE TABLE doce (" +
                    "  idDoce INTEGER NOT NULL," +
                    "  loginUsuario TEXT NOT NULL," +
                    "  nome TEXT NOT NULL," +
                    "  quant INTEGER NOT NULL," +
                    "  PRIMARY KEY (idDoce, loginUsuario)," +
                    "  CONSTRAINT fk_doce_usuario FOREIGN KEY (loginUsuario) REFERENCES usuario (login)" +
                    ");",

            "CREATE TABLE tipo (" +
                    "  idTipo INTEGER PRIMARY KEY," +
                    "  nome TEXT NOT NULL" +
                    ");",
            "INSERT INTO tipo (idTipo, nome) VALUES" +
                    "(1, 'Normal')," +
                    "(2, 'Fire')," +
                    "(3, 'Fighting')," +
                    "(4, 'Water')," +
                    "(5, 'Flying')," +
                    "(6, 'Grass')," +
                    "(7, 'Poison')," +
                    "(8, 'Electric')," +
                    "(9, 'Ground')," +
                    "(10, 'Psychic')," +
                    "(11, 'Rock')," +
                    "(12, 'Ice')," +
                    "(13, 'Bug')," +
                    "(14, 'Dragon')," +
                    "(15, 'Ghost')," +
                    "(16, 'Dark')," +
                    "(17, 'Steel')," +
                    "(18, 'Fairy');",
            "CREATE TABLE pokemontipo (" +
                    "  idPokemon INTEGER NOT NULL," +
                    "  idTipo INTEGER NOT NULL," +
                    "  PRIMARY KEY  (idPokemon,idTipo)," +
                    "  CONSTRAINT fk_pokemontipo_pokemon FOREIGN KEY (idPokemon) REFERENCES pokemon (idPokemon)," +
                    "  CONSTRAINT fk_pokemontipo_tipo FOREIGN KEY (idTipo) REFERENCES tipo (idTipo)" +
                    ");",
            criarTabelaUsuario("usuario"),
            "CREATE TABLE pokemonusuario (" +
                    "  login TEXT NOT NULL," +
                    "  idPokemon INTEGER NOT NULL," +
                    "  latitude REAL NOT NULL," +
                    "  longitude REAL NOT NULL," +
                    "  dtCaptura TEXT NOT NULL," +
                    "  estaBloqueado INTEGER NOT NULL DEFAULT 0," +
                    "  PRIMARY KEY  (login,idPokemon,dtCaptura)," +
                    "  CONSTRAINT fk_usuariopokemon_login FOREIGN KEY (login) REFERENCES usuario (login)," +
                    "  CONSTRAINT fk_usuariopokemon_pokemon FOREIGN KEY (idPokemon) REFERENCES pokemon (idPokemon)" +
                    ");",
            "CREATE TABLE tipoovo (" +
                    "  idTipoOvo TEXT PRIMARY KEY," +
                    "  foto INTEGER NOT NULL," +
                    "  fotoIncubadora INTEGER NOT NULL," +
                    "  quilometragem DOUBLE NOT NULL," +
                    "  cor TEXT NOT NULL" +
                    ");",
            "INSERT INTO tipoovo (idTipoOvo, foto, fotoIncubadora,quilometragem,cor) VALUES" +
                    "('C', "+R.drawable.ovo_verde+", "+R.drawable.incubadora_verde+",2,'Verde')," +
                    "('I', "+R.drawable.ovo_laranja+", "+R.drawable.incubadora_laranja+",5,'Laranja')," +
                    "('R', "+R.drawable.ovo_azul+", "+R.drawable.incubadora_azul+",7,'Azul')," +
                    "('L', "+R.drawable.ovo_vermelho+", "+R.drawable.incubadora_vermelha+",10,'Vermelho');",
            "CREATE TABLE ovo (" +
                    "  idOvo INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "  idPokemon INTEGER NOT NULL," +
                    "  idTipoOvo TEXT NOT NULL," +
                    "  loginUsuario TEXT NOT NULL," +
                    "  incubado INTEGER NOT NULL," +
                    "  chocado INTEGER NOT NULL," +
                    "  exibido INTEGER NOT NULL," +
                    "  KmAndado DOUBLE NOT NULL," +
                    "  CONSTRAINT fk_ovo_pokemon FOREIGN KEY (idPokemon) REFERENCES pokemon (idPokemon)," +
                    "  CONSTRAINT fk_ovo_tipoovo FOREIGN KEY (idTipoOvo) REFERENCES tipoovo (idTipoOvo)," +
                    "  CONSTRAINT fk_ovo_usuario FOREIGN KEY (loginUsuario) REFERENCES usuario (login)" +
                    ");",
            "CREATE TABLE pokestop (" +
                    "  idPokestop TEXT NOT NULL," +
                    "  latitude REAL NOT NULL," +
                    "  longitude REAL NOT NULL," +
                    "  disponivel BOOLEAN NOT NULL," +
                    "  PRIMARY KEY  (idPokestop)" +
                    ");",
            "CREATE TABLE interacaopokestop ("+
                    " idPokestop TEXT NOT NULL,"+
                    " loginUsuario TEXT NOT NULL,"+
                    " ultimoAcesso TEXT NOT NULL,"+
                    " PRIMARY KEY(idPokestop, loginUsuario),"+
                    " CONSTRAINT fk_interacaopokestop_pokestop FOREIGN KEY (idPokestop) REFERENCES pokestop (idPokestop),"+
                    " CONSTRAINT fk_interacaopokestop_usuario FOREIGN KEY (loginUsuario) REFERENCES usuario (login)"+
                    ");",
            "CREATE TABLE traducao (" +
                    "  ingles TEXT NOT NULL," +
                    "  portugues TEXT NOT NULL," +
                    "  PRIMARY KEY  (ingles)" +
                    ");",
            "INSERT INTO traducao (ingles, portugues) VALUES" +
                    "('accounting','Agência de Contabilidade'),"+
                    "('airport','aeroporto'),"+
                    "('amusement_park','Parque de Diversões'),"+
                    "('aquarium','Aquário'),"+
                    "('art_gallery','Galeria de Arte'),"+
                    "('atm','Caixa 24h'),"+
                    "('bakery','Padaria'),"+
                    "('bank','Banco'),"+
                    "('bar','Bar'),"+
                    "('beauty_salon','Salão de Beleza'),"+
                    "('bicycle_store','Loja de Bicicleta'),"+
                    "('book_store','Livraria'),"+
                    "('bowling_alley','Boliche'),"+
                    "('bus_station','Ponto de Ônibus'),"+
                    "('cafe','Café'),"+
                    "('campground','Área de Acampamento'),"+
                    "('car_dealer','Concecionária de Carros'),"+
                    "('car_rental','Aluguel de Carros'),"+
                    "('car_repair','Mecânico'),"+
                    "('car_wash','Lava Jato'),"+
                    "('casino','Cassino'),"+
                    "('cemetery','Cemitério'),"+
                    "('church','Igreja'),"+
                    "('city_hall','Câmara Municipal'),"+
                    "('clothing_store','Loja de Roupas'),"+
                    "('convenience_store','Loja de Conveniência'),"+
                    "('courthouse','Tribunal'),"+
                    "('dentist','Dentista'),"+
                    "('department_store','Loja de Departamento'),"+
                    "('doctor','Doutor'),"+
                    "('drugstore','Farmácia'),"+
                    "('electrician','Eletricista'),"+
                    "('embassy','Embaixada'),"+
                    "('fire_station','Corpo de Bombeiros'),"+
                    "('florist','Floricultura'),"+
                    "('funeral_home','Funerária'),"+
                    "('furniture_store','Loja de Móveis'),"+
                    "('gas_station','Posto de Gasolina'),"+
                    "('gym','Academia'),"+
                    "('hair_care','Cabeleleiro'),"+
                    "('hardware_store','Loja de Material de Construção'),"+
                    "('hindu_temple','Templo Hindu'),"+
                    "('home_goods_store','Loja de Artigos Domésticos'),"+
                    "('hospital','Hospital'),"+
                    "('insurance_agency','Agência de Seguros'),"+
                    "('jewelry_store','Joaleria'),"+
                    "('laundry','Lavanderia'),"+
                    "('lawyer','Advocacia'),"+
                    "('library','Biblioteca'),"+
                    "('light_rail_station','Estação de Metro Leve'),"+
                    "('liquor_store','Distribuidora de Bebidas'),"+
                    "('local_government_office','Escritório do Governo Local'),"+
                    "('locksmith','chaveiro'),"+
                    "('lodging','Pousada'),"+
                    "('meal_delivery','Entrega de Refeições'),"+
                    "('meal_takeaway','Refeições para Viagem'),"+
                    "('mosque','Mosqueiro'),"+
                    "('movie_rental','Locadora de Filmes'),"+
                    "('movie_theater','Cinema'),"+
                    "('moving_company','Fretista'),"+
                    "('museum','Museu'),"+
                    "('night_club','Balada'),"+
                    "('painter','Pintor'),"+
                    "('park','Parque'),"+
                    "('parking','Estacionamento'),"+
                    "('pet_store','Petshop'),"+
                    "('pharmacy','Farmácia'),"+
                    "('physiotherapist','Fisioterapeuta'),"+
                    "('plumber','Encanador'),"+
                    "('police','Estação de Polícia'),"+
                    "('post_office','Agência dos Correios'),"+
                    "('primary_school','Escola'),"+
                    "('real_estate_agency','Imobiliária'),"+
                    "('restaurant','Restaurante'),"+
                    "('roofing_contractor','Empreiteiro de Telhados'),"+
                    "('rv_park','Parque de Trailers'),"+
                    "('school','Escola'),"+
                    "('secondary_school','Colégio'),"+
                    "('shoe_store','Loja de Sapatos'),"+
                    "('shopping_mall','Shopping'),"+
                    "('spa','Spa'),"+
                    "('stadium','Estadio'),"+
                    "('storage','Depósito'),"+
                    "('store','Loja'),"+
                    "('subway_station','Estação de Metro'),"+
                    "('supermarket','Supermercado'),"+
                    "('synagogue','Sinagoga'),"+
                    "('taxi_stand','Ponto de Táxi'),"+
                    "('tourist_attraction','Atração Turística'),"+
                    "('train_station','Estação de Trem'),"+
                    "('transit_station','Estação de Trânsito'),"+
                    "('travel_agency','Agência de Viagens'),"+
                    "('university','Universidade'),"+
                    "('veterinary_care','Veterinária'),"+
                    "('zoo','Zoológico');"
    };

    private BancoDadosSingleton() {
        Context ctx = MyApp.getAppContext();
        // Abre o banco de dados já existente ou então cria um banco novo
        db = ctx.openOrCreateDatabase(NOME_BANCO, Context.MODE_PRIVATE, null);

        //busca por tabelas existentes no banco = "show tables" do MySQL
        //SELECT * FROM sqlite_master WHERE type = "table"
        Cursor c = buscar("sqlite_master", null, "type = 'table'", "");

        //Cria tabelas do banco de dados caso o mesmo estiver vazio.
        //Sempre os bancos criados pelo método openOrCreateDatabase() possuem uma tabela padrão "android_metadata"
        if(c.getCount() == 1){
            for(int i = 0; i < SCRIPT_DATABASE_CREATE.length; i++){
                db.execSQL(SCRIPT_DATABASE_CREATE[i]);
            }
            Log.i("BANCO_DADOS", "Criou tabelas do banco e as populou.");
        }
        else{
            //Banco já criado
            c.close();
            //precisamos garantir que os ids dos resources das imagens de ovo sejam os mesmos
            Class res = R.drawable.class;
            c = buscar("tipoovo", new String[]{"idTipoOvo", "foto", "fotoIncubadora"}, "", "");

            while (c.moveToNext()) {
                String idTipo = c.getString(c.getColumnIndex("idTipoOvo"));
                int fotoBanco = c.getInt(c.getColumnIndex("foto"));
                int incBanco = c.getInt(c.getColumnIndex("fotoIncubadora"));

                try {
                    String nomeFoto = "";
                    String nomeInc = "";

                    // Mapeia o ID do tipo para o nome do arquivo drawable
                    switch (idTipo) {
                        case "C": nomeFoto = "ovo_verde"; nomeInc = "incubadora_verde"; break;
                        case "I": nomeFoto = "ovo_laranja"; nomeInc = "incubadora_laranja"; break;
                        case "R": nomeFoto = "ovo_azul"; nomeInc = "incubadora_azul"; break;
                        case "L": nomeFoto = "ovo_vermelho"; nomeInc = "incubadora_vermelha"; break;
                    }

                    Field fFoto = res.getDeclaredField(nomeFoto);
                    Field fInc = res.getDeclaredField(nomeInc);

                    // Se o ID no banco for diferente do ID atual do R.drawable, atualiza
                    if (fFoto.getInt(null) != fotoBanco || fInc.getInt(null) != incBanco) {
                        ContentValues ct = new ContentValues();
                        ct.put("foto", fFoto.getInt(null));
                        ct.put("fotoIncubadora", fInc.getInt(null));
                        atualizar("tipoovo", ct, "idTipoOvo='" + idTipo + "'");
                    }
                } catch (Exception e) {
                    Log.e("BANCO_DADOS", "Erro ao atualizar IDs de tipoovo: " + e.getMessage());
                }
            }
            c.close(); // Fecha o cursor após o uso
        }

        c.close();

        // Rodam em TODA abertura: o banco não tem versionamento, então cada ajuste
        // de esquema precisa ser idempotente para funcionar em instalações existentes.
        migrarUsuarioSemSenha();
        db.execSQL(SCRIPT_RELATO_PENDENTE);
        db.execSQL(SCRIPT_DADOS_JOGO);

        Log.i("BANCO_DADOS", "Abriu conexão com o banco.");
    }

    // Versões antigas guardavam a senha em texto puro na tabela usuario.
    // O SQLite do Android 7 (API 24) não tem DROP COLUMN, então a tabela é reconstruída.
    // Os dados (nível, xp, capturas, doces...) são preservados; a sessão antiga é encerrada
    // porque ainda não existe refresh token salvo (o usuário faz login uma única vez).
    private void migrarUsuarioSemSenha() {
        boolean temSenha = false;
        Cursor info = db.rawQuery("PRAGMA table_info(usuario)", null);
        int colNome = info.getColumnIndex("name");
        while (info.moveToNext()) {
            if ("senha".equals(info.getString(colNome))) temSenha = true;
        }
        info.close();
        if (!temSenha) return;

        db.beginTransaction();
        try {
            db.execSQL(criarTabelaUsuario("usuario_nova"));
            db.execSQL("INSERT INTO usuario_nova (login, nome, sexo, foto, dtCadastro, temSessao, nivel, xp) " +
                    "SELECT login, nome, sexo, foto, dtCadastro, 'NAO', nivel, xp FROM usuario");
            db.execSQL("DROP TABLE usuario");
            db.execSQL("ALTER TABLE usuario_nova RENAME TO usuario");
            db.setTransactionSuccessful();
            Log.i("BANCO_DADOS", "Migração: coluna senha removida da tabela usuario.");
        } finally {
            db.endTransaction();
        }
    }

    public static BancoDadosSingleton getInstance(){
        return INSTANCE;
    }

    // Insere um novo registro
    public long inserir(String tabela, ContentValues valores) {
        long id = db.insert(tabela, null, valores);

        Log.i("BANCO_DADOS", "Cadastrou registro com o id [" + id + "]");
        return id;
    }

    // Atualiza registros
    public int atualizar(String tabela, ContentValues valores, String where) {
        int count = db.update(tabela, valores, where, null);

        Log.i("BANCO_DADOS", "Atualizou [" + count + "] registros");
        return count;
    }

    // Deleta registros
    public int deletar(String tabela, String where) {
        int count = db.delete(tabela, where, null);

        Log.i("BANCO_DADOS", "Deletou [" + count + "] registros");
        return count;
    }

    // Insere ignorando conflito de chave (ex.: doce que o usuário já tem)
    // Insere ou, se a chave primária já existir, substitui a linha inteira
    public long salvarOuSubstituir(String tabela, ContentValues valores) {
        return db.insertWithOnConflict(tabela, null, valores, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public long inserirSeNaoExistir(String tabela, ContentValues valores) {
        return db.insertWithOnConflict(tabela, null, valores, SQLiteDatabase.CONFLICT_IGNORE);
    }

    // Versões com parâmetros (?): valores digitados pelo usuário (login/e-mail) nunca são
    // concatenados no SQL. Um e-mail com apóstrofo quebrava as queries antigas.
    public int atualizar(String tabela, ContentValues valores, String where, String[] args) {
        int count = db.update(tabela, valores, where, args);
        Log.i("BANCO_DADOS", "Atualizou [" + count + "] registros");
        return count;
    }

    public int deletar(String tabela, String where, String[] args) {
        int count = db.delete(tabela, where, args);
        Log.i("BANCO_DADOS", "Deletou [" + count + "] registros");
        return count;
    }

    public Cursor buscar(String tabela, String colunas[], String where, String[] args, String orderBy) {
        Cursor c = db.query(tabela, colunas, where, args, null, null, orderBy);
        Log.i("BANCO_DADOS", "Realizou uma busca e retornou [" + c.getCount() + "] registros.");
        return c;
    }

    // Busca registros
    public Cursor buscar(String tabela, String colunas[], String where, String orderBy) {
        Cursor c;
        if(!where.equals(""))
            c = db.query(tabela, colunas, where, null, null, null, orderBy);
        else
            c = db.query(tabela, colunas, null, null, null, null, orderBy);

        Log.i("BANCO_DADOS", "Realizou uma busca e retornou [" + c.getCount() + "] registros.");
        return c;
    }

    // Abre conexão com o banco
    public void abrir() {
        Context ctx = MyApp.getAppContext();
        // Abre o banco de dados já existente
        db = ctx.openOrCreateDatabase(NOME_BANCO, Context.MODE_PRIVATE, null);
        Log.i("BANCO_DADOS", "Abriu conexão com o banco.");
    }

    // Fecha o banco
    public void fechar() {
        // fecha o banco de dados
        if (db != null) {
            db.close();
            Log.i("BANCO_DADOS", "Fechou conexão com o Banco.");
        }
    }
}
