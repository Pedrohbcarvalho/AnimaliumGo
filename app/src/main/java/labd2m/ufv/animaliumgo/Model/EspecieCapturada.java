package labd2m.ufv.animaliumgo.Model;

import java.util.ArrayList;

/**
 * Created by Lucas on 08/12/2016.
 */
public class EspecieCapturada {
    private double latitude;
    private double longitude;
    private String dtCaptura;
    private int estaBloqueado;

    protected EspecieCapturada(double latitude, double longitude, String dtCaptura){
        this.latitude = latitude;
        this.longitude = longitude;
        this.dtCaptura = dtCaptura;
    }

    public EspecieCapturada() {
    }

    public double getLatitude() {
        return latitude;
    }

    public void setLatitude(double latitude) {
        this.latitude = latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public void setLongitude(double longitude) {
        this.longitude = longitude;
    }

    public String getDtCaptura() {
        return dtCaptura;
    }

    public void setDtCaptura(String dtCaptura) {
        this.dtCaptura = dtCaptura;
    }

    public int getEstaBloqueado() {
        return estaBloqueado;
    }

    public void setEstaBloqueado(int estaBloqueado) {
        this.estaBloqueado = estaBloqueado;
    }
}
