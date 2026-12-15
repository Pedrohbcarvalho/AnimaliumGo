package labd2m.ufv.animaliumgo.Model; // Ou o pacote onde você decidir guardar

import java.util.List;

import com.google.gson.JsonObject;

import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import okhttp3.ResponseBody;

import retrofit2.Call;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Multipart;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.Part;
import retrofit2.http.Path;
import retrofit2.http.Body;
import retrofit2.http.Query;

public interface BackendApi {

    // Todas as espécies, cada uma com suas zonas de habitat (retangulos). Guardadas no aparelho
    // pelo DadosDoJogo para o sorteio local.
    @GET("api/animais")
    Call<List<Animal>> getAnimais();

    // Dados de um animal específico (inclui retângulos de spawn)
    @GET("api/animais/{id}")
    Call<Animal> getAnimal(@Path("id") int idAnimal);

    // Resposta: {"token", "refreshToken", "expiresAt", "user"}
    @POST("api/auth/login")
    Call<JsonObject> fazerLogin(@Body JsonObject loginData);

    // Body: {"nome", "email", "password", "sexo"}. Depois do cadastro o app faz o login normal.
    @POST("api/auth/register")
    Call<JsonObject> registrar(@Body JsonObject dados);

    // Body: {"refreshToken"}. Resposta: {"token", "refreshToken", "expiresAt"}.
    // 401 = refresh token inválido/revogado (o usuário precisa logar de novo).
    @POST("api/auth/refresh")
    Call<JsonObject> renovarSessao(@Body JsonObject body);

    // Perfil do usuário logado (id, nome, sexo, foto, nivel, xp, isAdmin, email...)
    @GET("api/usuarios/me")
    Call<PerfilUsuario> getMeuPerfil();

    // Informa uma ação que gera XP; o backend decide o valor e recalcula o nível.
    // Body: {"acao": "pokestop" | "choca"}. Resposta: usuário atualizado (com xp e nivel).
    // Exclui a conta do jogador logado (Auth + capturas, relatos VGI, ovos e fotos). Responde 204.
    @DELETE("api/usuarios/me")
    Call<Void> excluirMinhaConta();

    @PATCH("api/usuarios/me/progresso")
    Call<JsonObject> atualizarProgresso(@Body JsonObject progresso);

    // Registra uma catalogação. Body: {"idAnimal": int, "latitude": double, "longitude": double}
    // e, para espécie recebida por troca, "origem": "troca" + "idUsuarioParceiro" (o backend não
    // checa área nem horário, mas exige que o parceiro tenha a espécie).
    // Resposta: a captura + {"progresso": {"xp", "nivel"}} (sem progresso quando origem = troca).
    @POST("api/capturas")
    Call<JsonObject> registrarCaptura(@Body JsonObject captura);

    // Espécies que o usuário logado já obteve (1 por espécie). Resposta: Animal[] puro.
    @GET("api/capturas/me")
    Call<List<Animal>> getMinhasCapturas();

    // Cada registro do Diário com ponto, data e origem (catalogação, ovo ou troca), do mais
    // recente ao mais antigo. Usado pelo Mapa do Diário.
    @GET("api/capturas/me/registros")
    Call<List<RegistroDiario>> getMeusRegistros();

    // Faz a ponte para a submissão de relatórios do VGI
    // @Multipart é usado porque vamos enviar a foto como um arquivo binário,
    // exatamente da mesma forma que o Express recebe via 'multer' no backend.
    @Multipart
    @POST("api/vgi")
    Call<JsonObject> enviarAvistamento(
            @Part MultipartBody.Part arquivo,
            @Part("idAnimalSugerido") RequestBody idAnimalSugerido,
            @Part("latitude") RequestBody latitude,
            @Part("longitude") RequestBody longitude
    );

    // Relatos VGI só do usuário logado (mais recentes primeiro)
    @GET("api/vgi/me")
    Call<List<ReportVgi>> getMeusRelatosVgi();

    // Eventos com dataInicio <= agora <= dataFim
    @GET("api/eventos/ativos")
    Call<List<Evento>> getEventosAtivos();

    // Todos os eventos (inclusive agendados), com espécies, taxas e zonas. O sorteio local
    // filtra pela data, então um evento que começa depois de baixado já vale.
    @GET("api/eventos")
    Call<List<Evento>> getEventos();

    // Ovos do jogador (o servidor guarda os ovos e decide a eclosão)
    @GET("api/ovos/me")
    Call<RespostaOvos> getMeusOvos();

    // Pega um ovo depois de interagir com uma UFVStop. 409 = inventário cheio (9 ovos).
    @POST("api/ovos")
    Call<Ovo> pegarOvo();

    // 409 = já há 3 ovos incubados
    @PATCH("api/ovos/{id}/incubar")
    Call<Ovo> incubarOvo(@Path("id") int idOvo);

    // Body: {"km", "latitude", "longitude"}. Soma os km nos ovos incubados e choca os que
    // completarem a distância (a espécie já volta registrada no Diário).
    @POST("api/ovos/caminhada")
    Call<RespostaOvos> registrarCaminhada(@Body JsonObject caminhada);

    // Relatos VGI aprovados: só idReport, espécie e coordenadas (sem foto e sem autor)
    // Rota a pé até um animal ou UFVStop (origem e destino como "lat,lng"). O servidor consulta
    // a API Directions do Google e devolve o JSON dela sem alterações; a chave fica só no servidor.
    @GET("api/rotas")
    Call<ResponseBody> getRota(@Query("origem") String origem, @Query("destino") String destino);

    @GET("api/vgi/aprovados")
    Call<List<RelatoAprovado>> getRelatosAprovados();
}
