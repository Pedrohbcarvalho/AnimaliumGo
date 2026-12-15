package teste.lucasvegi.pokemongooffline.Util;

import android.graphics.Color;
import android.webkit.WebView;

// Bolinhas girando (assets/loading.gif) numa WebView de fundo transparente.
// Abrir o GIF direto (loadUrl) faz o Chromium montar uma "página de imagem" com fundo próprio
// (o quadrado branco); com uma página nossa de fundo transparente, só as bolinhas aparecem.
public final class LoaderGif {

    private static final String HTML =
            "<html><body style=\"margin:0;background:transparent\">"
                    + "<img src=\"loading.gif\" style=\"width:100%\"></body></html>";

    private LoaderGif() {
    }

    public static void mostrar(WebView webView) {
        webView.setBackgroundColor(Color.TRANSPARENT);
        webView.loadDataWithBaseURL("file:///android_asset/", HTML, "text/html", "utf-8", null);
    }
}
