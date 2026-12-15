package labd2m.ufv.animaliumgo.Controller;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.util.Log;
import android.view.View;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import labd2m.ufv.animaliumgo.Model.RetrofitClient;
import labd2m.ufv.animaliumgo.Util.LinksUtil;
import labd2m.ufv.animaliumgo.Util.RedeUtil;
import labd2m.ufv.animaliumgo.R;

public class CadastrarActivity extends Activity {

    // Mesma regra de senha do site e do backend (todos os itens são obrigatórios)
    private static final String[] REGRAS_SENHA = {
            "Pelo menos 8 caracteres",
            "Letras maiúsculas e minúsculas",
            "Pelo menos um número (0-9)",
            "Caractere especial (!@#$%...)"
    };
    private static final int COR_REGRA_OK = Color.parseColor("#2E7D32");
    private static final int COR_REGRA_PENDENTE = Color.parseColor("#5F6B5C");

    private TextView txtRegrasSenha;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cadastrar);

        txtRegrasSenha = (TextView) findViewById(R.id.txtRegrasSenha);
        EditText edtSenha = (EditText) findViewById(R.id.edtSenhaCadastro);
        atualizarRegrasSenha("");
        edtSenha.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) { }

            @Override
            public void afterTextChanged(Editable s) {
                atualizarRegrasSenha(s.toString());
            }
        });
    }

    // Retorna quais regras a senha cumpre, na mesma ordem de REGRAS_SENHA
    private static boolean[] avaliarSenha(String senha) {
        boolean temMaiuscula = false, temMinuscula = false, temNumero = false, temEspecial = false;
        for (char c : senha.toCharArray()) {
            if (c >= 'A' && c <= 'Z') temMaiuscula = true;
            else if (c >= 'a' && c <= 'z') temMinuscula = true;
            else if (c >= '0' && c <= '9') temNumero = true;
            else temEspecial = true;
        }
        return new boolean[]{senha.length() >= 8, temMaiuscula && temMinuscula, temNumero, temEspecial};
    }

    private static boolean senhaValida(String senha) {
        for (boolean ok : avaliarSenha(senha)) {
            if (!ok) return false;
        }
        return true;
    }

    // Lista os requisitos com ✓ (verde) quando cumpridos e • (cinza) quando pendentes
    private void atualizarRegrasSenha(String senha) {
        boolean[] resultado = avaliarSenha(senha);
        SpannableStringBuilder texto = new SpannableStringBuilder();
        for (int i = 0; i < REGRAS_SENHA.length; i++) {
            int inicio = texto.length();
            texto.append(resultado[i] ? "✓ " : "• ").append(REGRAS_SENHA[i]);
            texto.setSpan(new ForegroundColorSpan(resultado[i] ? COR_REGRA_OK : COR_REGRA_PENDENTE),
                    inicio, texto.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (i < REGRAS_SENHA.length - 1) texto.append("\n");
        }
        txtRegrasSenha.setText(texto);
    }

    public void clickPoliticaPrivacidade(View v) {
        LinksUtil.abrir(this, LinksUtil.PRIVACIDADE);
    }

    public void clickVoltar(View v){
        Intent it = new Intent(this,LoginActivity.class);
        startActivity(it);
        finish();
    }

    public void clickCadastrarUser(View v){
        try {
            Log.i("CADASTRO", "Cadastrando o usuário no sistema...");

            boolean cadOk = true;

            EditText edtNome = (EditText) findViewById(R.id.edtNomeCadastro);

            EditText edtUsuario = (EditText) findViewById(R.id.edtUsuarioCadastro);

            EditText edtSenha = (EditText) findViewById(R.id.edtSenhaCadastro);
            EditText edtConfirmaSenha = (EditText) findViewById(R.id.edtConfirmacaoSenhaCadastro);
            RadioGroup sexo = (RadioGroup) findViewById(R.id.grupoSexo);

            //obtem dados informados pelo usuário
            String nome = edtNome.getText().toString();
            String user = edtUsuario.getText().toString().trim(); // e-mail
            String senha = edtSenha.getText().toString();
            String confSenha = edtConfirmaSenha.getText().toString();
            String nomeSexo = "";

            //obtem informação do radio group
            if (sexo.getCheckedRadioButtonId() == R.id.sexoMasculino)
                nomeSexo = "M";
            else
                nomeSexo = "F";

            //Verifica preenchimento de campos obrigatórios e valida dados
            if (nome.length() == 0 || nome.length() > 50) {
                Toast.makeText(this, "Informe um nome com até 50 caracteres!", Toast.LENGTH_SHORT).show();
                cadOk = false;
            } else if (!android.util.Patterns.EMAIL_ADDRESS.matcher(user).matches()) {
                Toast.makeText(this, "Informe um e-mail válido!", Toast.LENGTH_SHORT).show();
                cadOk = false;
            } else if (!senhaValida(senha)) {
                Toast.makeText(this, "A senha ainda não cumpre todos os requisitos listados abaixo do campo.", Toast.LENGTH_LONG).show();
                cadOk = false;
            } else if (senha.length() > 45) {
                Toast.makeText(this, "A senha deve ter no máximo 45 caracteres!", Toast.LENGTH_SHORT).show();
                cadOk = false;
            } else if (confSenha.length() == 0) {
                Toast.makeText(this, "Informe a confirmação da senha!", Toast.LENGTH_SHORT).show();
                cadOk = false;
            } else if (!senha.equals(confSenha)) {
                Toast.makeText(this, "Confirmação de senha inválida!\nDigite-a novamente.", Toast.LENGTH_SHORT).show();
                cadOk = false;
            }

            //Cadastra no servidor (a conta é criada no Supabase Auth) e depois entra pelo login normal
            if (cadOk) {
                cadastrarNoServidor(nome, user, senha, nomeSexo);
            }

        }catch (Exception e){
            Log.e("CADASTRO", "ERRO: " + e.getMessage());
        }
    }

    // A senha só trafega nesta requisição (e no login logo em seguida); nunca é salva no aparelho
    private void cadastrarNoServidor(String nome, final String email, final String senha, String sexo) {
        if (!RedeUtil.temInternet(this)) {
            Toast.makeText(this, "Sem internet. Conecte-se para criar sua conta.", Toast.LENGTH_LONG).show();
            return;
        }

        JsonObject dados = new JsonObject();
        dados.addProperty("nome", nome);
        dados.addProperty("email", email);
        dados.addProperty("password", senha);
        dados.addProperty("sexo", sexo);

        Toast.makeText(this, "Criando conta...", Toast.LENGTH_SHORT).show();

        RetrofitClient.getApi().registrar(dados).enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                if (isFinishing() || isDestroyed()) return;

                if (response.isSuccessful()) {
                    Toast.makeText(CadastrarActivity.this, "Conta criada!", Toast.LENGTH_SHORT).show();
                    LoginActivity.autenticarEEntrar(CadastrarActivity.this, email, senha);
                } else if (response.code() == 409) {
                    Toast.makeText(CadastrarActivity.this, "Este e-mail já está cadastrado.", Toast.LENGTH_LONG).show();
                } else {
                    Log.e("CADASTRO", "Erro no cadastro: " + response.code());
                    // 400: o backend explica o problema (ex.: requisito de senha faltando)
                    String msg = response.code() == 400 ? lerMensagemErro(response) : null;
                    Toast.makeText(CadastrarActivity.this,
                            msg != null ? msg : "Problemas ao cadastrar. Confira os dados e tente novamente.",
                            Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(Call<JsonObject> call, Throwable t) {
                Log.e("CADASTRO", "Falha de conexão: " + t.getMessage());
                if (isFinishing() || isDestroyed()) return;
                Toast.makeText(CadastrarActivity.this, "Não foi possível falar com o servidor. Verifique sua internet.", Toast.LENGTH_LONG).show();
            }
        });
    }

    // Lê o campo "error" do corpo de erro da API ({ "error": "..." }); null se não conseguir
    private static String lerMensagemErro(Response<?> response) {
        try {
            if (response.errorBody() == null) return null;
            JsonObject corpo = JsonParser.parseString(response.errorBody().string()).getAsJsonObject();
            return corpo.has("error") ? corpo.get("error").getAsString() : null;
        } catch (Exception e) {
            Log.e("CADASTRO", "Erro ao ler resposta: " + e.getMessage());
            return null;
        }
    }
}
