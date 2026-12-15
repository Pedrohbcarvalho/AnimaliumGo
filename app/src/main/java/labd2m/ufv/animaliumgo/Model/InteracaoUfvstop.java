package labd2m.ufv.animaliumgo.Model;

import java.io.Serializable;
import java.util.Date;

public class InteracaoUfvstop implements Serializable {
    private Ufvstop p;
    private Usuario user;
    private Date ultimoAcesso;

    public InteracaoUfvstop(Ufvstop p, Usuario user, Date ultimoAcesso){
        this.p = p;
        this.user = user;
        this.ultimoAcesso = ultimoAcesso;
    }

    public Ufvstop getPokestop() {
        return p;
    }

    public void setPokestop(Ufvstop p) {
        this.p = p;
    }

    public Usuario getUser() {
        return user;
    }

    public void setUser(Usuario user) {
        this.user = user;
    }

    public Date getUltimoAcesso() {
        return ultimoAcesso;
    }

    public void setUltimoAcesso(Date ultimoAcesso) {
        this.ultimoAcesso = ultimoAcesso;
    }
}
