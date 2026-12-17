package labd2m.ufv.animaliumgo.Util;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

// Páginas públicas do site do Animálium GO (as mesmas informadas na Google Play)
public final class LinksUtil {

    public static final String SITE = "https://animalium-go-web.vercel.app";
    public static final String PRIVACIDADE = SITE + "/privacidade";
    public static final String EXCLUIR_CONTA = SITE + "/excluir-conta";

    private LinksUtil() {
    }

    // Abre a página no navegador do aparelho
    public static void abrir(Activity activity, String url) {
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(activity, "Nenhum navegador encontrado. Acesse " + url, Toast.LENGTH_LONG).show();
        }
    }
}
