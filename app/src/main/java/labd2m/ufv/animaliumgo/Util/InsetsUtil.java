package labd2m.ufv.animaliumgo.Util;

import android.app.Activity;
import android.app.Application;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

// A partir do Android 15 o app é desenhado atrás das barras de status e de navegação
// (edge-to-edge obrigatório). Para manter a aparência de sempre, o conteúdo de toda tela ganha um
// espaçamento do tamanho das barras, e as barras ficam claras com ícones escuros.
// Feito num lugar só (MyApp) para não mexer em cada tela. No Android 14 ou anterior nada muda.
public final class InsetsUtil {

    private InsetsUtil() {
    }

    public static void registrar(Application app) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return;

        app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            // Depois do onCreate da tela, quando o setContentView já rodou
            @Override
            public void onActivityPostCreated(@NonNull Activity activity, @Nullable Bundle estado) {
                aplicar(activity);
            }

            @Override public void onActivityCreated(@NonNull Activity a, @Nullable Bundle b) { }
            @Override public void onActivityStarted(@NonNull Activity a) { }
            @Override public void onActivityResumed(@NonNull Activity a) { }
            @Override public void onActivityPaused(@NonNull Activity a) { }
            @Override public void onActivityStopped(@NonNull Activity a) { }
            @Override public void onActivitySaveInstanceState(@NonNull Activity a, @NonNull Bundle b) { }
            @Override public void onActivityDestroyed(@NonNull Activity a) { }
        });
    }

    private static void aplicar(Activity activity) {
        View conteudo = activity.findViewById(android.R.id.content);
        if (conteudo == null) return;

        // Fundo das barras = fundo da janela (claro), então os ícones precisam ser escuros
        WindowInsetsControllerCompat controle =
                WindowCompat.getInsetsController(activity.getWindow(), activity.getWindow().getDecorView());
        controle.setAppearanceLightStatusBars(true);
        controle.setAppearanceLightNavigationBars(true);

        // Com adjustResize, o teclado também empurra o conteúdo (no Android 15+ o sistema não faz mais isso)
        int modoTeclado = activity.getWindow().getAttributes().softInputMode
                & WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST;
        final boolean incluirTeclado = modoTeclado == WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE;

        ViewCompat.setOnApplyWindowInsetsListener(conteudo, (v, insets) -> {
            Insets barras = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            int baixo = barras.bottom;
            if (incluirTeclado) {
                baixo = Math.max(baixo, insets.getInsets(WindowInsetsCompat.Type.ime()).bottom);
            }
            v.setPadding(barras.left, barras.top, barras.right, baixo);
            return WindowInsetsCompat.CONSUMED;
        });
        ViewCompat.requestApplyInsets(conteudo);
    }
}
