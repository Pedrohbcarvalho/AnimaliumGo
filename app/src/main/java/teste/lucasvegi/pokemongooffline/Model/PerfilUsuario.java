package teste.lucasvegi.pokemongooffline.Model;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;

// Classe de dados pura: espelha o JSON de GET /api/usuarios/me
// (e o objeto "user" de POST /api/auth/login).
public class PerfilUsuario implements Serializable {

    @SerializedName("id")
    private String id; // UUID do Supabase Auth

    @SerializedName("nome")
    private String nome;

    @SerializedName("sexo")
    private String sexo; // "M" | "F"

    @SerializedName("email")
    private String email; // vem do Supabase Auth, não da tabela Usuario

    @SerializedName("dtCadastro")
    private String dtCadastro; // ISO 8601

    @SerializedName("nivel")
    private int nivel;

    @SerializedName("xp")
    private int xp;

    @SerializedName("isAdmin")
    private boolean admin;

    public PerfilUsuario() {
    }

    public PerfilUsuario(String id, String nome, String sexo, String email,
                         String dtCadastro, int nivel, int xp, boolean admin) {
        this.id = id;
        this.nome = nome;
        this.sexo = sexo;
        this.email = email;
        this.dtCadastro = dtCadastro;
        this.nivel = nivel;
        this.xp = xp;
        this.admin = admin;
    }

    // Getters
    public String getId() { return id; }
    public String getNome() { return nome; }
    public String getSexo() { return sexo; }
    public String getEmail() { return email; }
    public String getDtCadastro() { return dtCadastro; }
    public int getNivel() { return nivel; }
    public int getXp() { return xp; }
    public boolean isAdmin() { return admin; }

    // Setters
    public void setId(String id) { this.id = id; }
    public void setNome(String nome) { this.nome = nome; }
    public void setSexo(String sexo) { this.sexo = sexo; }
    public void setEmail(String email) { this.email = email; }
    public void setDtCadastro(String dtCadastro) { this.dtCadastro = dtCadastro; }
    public void setNivel(int nivel) { this.nivel = nivel; }
    public void setXp(int xp) { this.xp = xp; }
    public void setAdmin(boolean admin) { this.admin = admin; }
}
