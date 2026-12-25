package it.quadrante.ponte;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

/** Pezzi della pagina in stile iOS: schede arrotondate, righe separate da un filo, interruttori e selettori. */
final class Mattoni {

    interface Scelta {
        void scelto(int quale);
    }

    /** Riga di una scheda: nome a sinistra, valore grigio o interruttore a destra. */
    static final class Riga {
        final LinearLayout vista;
        final TextView nome, valore;
        Switch interruttore;
        View filo;

        Riga(LinearLayout vista, TextView nome, TextView valore) {
            this.vista = vista;
            this.nome = nome;
            this.valore = valore;
        }

        void mostra(boolean si) {
            vista.setVisibility(si ? View.VISIBLE : View.GONE);
            if (filo != null) filo.setVisibility(vista.getVisibility());
        }

        void valore(String s) {
            if (!s.contentEquals(valore.getText())) valore.setText(s);
        }

        void acceso(boolean si) {
            if (interruttore.isChecked() != si) interruttore.setChecked(si);
        }
    }

    final int fondo, scheda, testo, tenue, filo, blu, verde, rosso, arancio, grigio, rilievo;
    final Typeface normale, medio, forte;
    private final Activity a;
    private final float dp;

    Mattoni(Activity a) {
        this.a = a;
        dp = a.getResources().getDisplayMetrics().density;
        boolean buio = (a.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        fondo = buio ? 0xFF000000 : 0xFFF2F2F7;
        scheda = buio ? 0xFF1C1C1E : 0xFFFFFFFF;
        testo = buio ? 0xFFFFFFFF : 0xFF000000;
        tenue = buio ? 0xFF98989F : 0xFF6D6D72;
        filo = buio ? 0xFF38383A : 0xFFD8D8DC;
        grigio = buio ? 0xFF39393D : 0xFFE5E5EA;
        rilievo = buio ? 0xFF636366 : 0xFFFFFFFF;
        blu = buio ? 0xFF0A84FF : 0xFF007AFF;
        verde = buio ? 0xFF30D158 : 0xFF34C759;
        rosso = buio ? 0xFFFF453A : 0xFFFF3B30;
        arancio = buio ? 0xFFFF9F0A : 0xFFFF9500;
        normale = Typeface.createFromAsset(a.getAssets(), "inter-400.ttf");
        medio = Typeface.createFromAsset(a.getAssets(), "inter-600.ttf");
        forte = Typeface.createFromAsset(a.getAssets(), "inter-700.ttf");
        a.getWindow().setStatusBarColor(fondo);
        a.getWindow().setNavigationBarColor(fondo);
        a.getWindow().getDecorView().setSystemUiVisibility(buio ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
    }

    int px(float d) {
        return Math.round(d * dp);
    }

    LinearLayout colonna() {
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    TextView scritta(LinearLayout l, String s, float corpo, Typeface f, int colore) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(corpo);
        t.setTypeface(f);
        t.setTextColor(colore);
        t.setLineSpacing(0, 1.15f);
        l.addView(t);
        return t;
    }

    static Drawable tondo(int colore, float raggio) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(colore);
        g.setCornerRadius(raggio);
        return g;
    }

    private Drawable premibile(Drawable sotto, float raggio) {
        return new RippleDrawable(ColorStateList.valueOf(0x22808080), sotto, tondo(Color.WHITE, raggio));
    }

    /** Scheda arrotondata con titolo sopra, facoltativo. */
    LinearLayout scheda(LinearLayout l, String titolo) {
        if (titolo != null) {
            TextView t = scritta(l, titolo, 20, forte, testo);
            t.setPadding(px(4), px(28), px(4), px(8));
        }
        LinearLayout s = colonna();
        s.setBackground(tondo(scheda, px(20)));
        s.setClipToOutline(true);
        l.addView(s);
        return s;
    }

    /** Spiegazione grigia sotto una scheda. */
    TextView nota(LinearLayout l, String s) {
        TextView t = scritta(l, s, 13, normale, tenue);
        t.setPadding(px(16), px(8), px(16), 0);
        return t;
    }

    Riga riga(LinearLayout scheda, String nome, String valore, Runnable r) {
        View filo = null;
        if (scheda.getChildCount() > 0) {
            filo = new View(a);
            filo.setBackgroundColor(this.filo);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, Math.max(1, px(.6f)));
            p.leftMargin = px(16);
            scheda.addView(filo, p);
        }
        LinearLayout l = new LinearLayout(a);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setMinimumHeight(px(52));
        l.setPadding(px(16), px(8), px(16), px(8));
        TextView n = scritta(l, nome, 16, normale, r == null || valore != null ? testo : blu);
        n.setLayoutParams(new LinearLayout.LayoutParams(0, -2, valore == null || valore.isEmpty() ? 1 : 1.1f));
        TextView v = scritta(l, valore == null ? "" : valore, 15, normale, tenue);
        v.setGravity(Gravity.END);
        if (valore != null) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
            p.leftMargin = px(12);
            v.setLayoutParams(p);
        }
        if (r != null) {
            l.setBackground(premibile(null, 0));
            l.setOnClickListener(x -> r.run());
            if (valore != null) scritta(l, "  ›", 18, normale, tenue);
        }
        scheda.addView(l);
        Riga q = new Riga(l, n, v);
        q.filo = filo;
        return q;
    }

    /** Pallino colorato in fondo alla riga. */
    void pallino(Riga q, int colore) {
        if (!(q.valore.getTag() instanceof Integer) || (Integer) q.valore.getTag() != colore) {
            q.valore.setTag(colore);
            GradientDrawable g = (GradientDrawable) tondo(colore, px(12));
            g.setSize(px(24), px(24));
            g.setStroke(Math.max(1, px(.6f)), tenue);
            q.valore.setCompoundDrawablePadding(px(8));
            q.valore.setCompoundDrawablesWithIntrinsicBounds(null, null, g, null);
        }
    }

    /** Colori fra cui scegliere, cinque per riga; quello attuale ha un bordo. */
    LinearLayout tavolozza(int[] colori, String[] nomi, int attuale, Scelta s) {
        LinearLayout l = colonna();
        l.setPadding(px(14), px(12), px(14), 0);
        LinearLayout fila = null;
        for (int i = 0; i < colori.length; i++) {
            if (i % 5 == 0) {
                fila = new LinearLayout(a);
                l.addView(fila);
            }
            int quale = i;
            LinearLayout c = colonna();
            c.setGravity(Gravity.CENTER_HORIZONTAL);
            c.setPadding(0, px(6), 0, px(6));
            View v = new View(a);
            GradientDrawable g = (GradientDrawable) tondo(colori[i], px(21));
            g.setStroke(px(colori[i] == attuale ? 3 : .6f), colori[i] == attuale ? blu : tenue);
            v.setBackground(g);
            c.addView(v, new LinearLayout.LayoutParams(px(42), px(42)));
            TextView t = scritta(c, nomi[i], 12, colori[i] == attuale ? medio : normale, testo);
            t.setPadding(0, px(4), 0, 0);
            t.setGravity(Gravity.CENTER);
            c.setContentDescription(nomi[i]);
            c.setOnClickListener(x -> s.scelto(quale));
            fila.addView(c, new LinearLayout.LayoutParams(0, -2, 1));
        }
        return l;
    }

    Riga interruttore(LinearLayout scheda, String nome, Runnable r) {
        Riga q = riga(scheda, nome, null, r);
        q.nome.setTextColor(testo);
        Switch s = new Switch(a);
        int[][] stati = {{android.R.attr.state_checked}, {}};
        // Binario disegnato qui: quello di sistema è semitrasparente e cambia da un telefono all'altro.
        android.graphics.drawable.StateListDrawable binario = new android.graphics.drawable.StateListDrawable();
        binario.addState(stati[0], pista(verde));
        binario.addState(stati[1], pista(grigio));
        s.setTrackTintList(null);
        s.setTrackDrawable(binario);
        GradientDrawable pomello = new GradientDrawable();
        pomello.setShape(GradientDrawable.OVAL);
        pomello.setColor(Color.WHITE);
        pomello.setStroke(px(2), Color.TRANSPARENT);
        pomello.setSize(px(28), px(28));
        s.setThumbTintList(null);
        s.setThumbDrawable(pomello);
        s.setSwitchMinWidth(px(50));
        s.setClickable(false); // si tocca tutta la riga
        s.setFocusable(false);
        q.vista.addView(s);
        q.interruttore = s;
        return q;
    }

    private Drawable pista(int colore) {
        GradientDrawable g = (GradientDrawable) tondo(colore, px(14));
        g.setSize(px(50), px(28));
        return g;
    }

    /** Selettore a segmenti; restituisce chi lo aggiorna quando la scelta cambia. */
    Scelta segmenti(LinearLayout scheda, String[] nomi, int scelto, Scelta s) {
        LinearLayout l = new LinearLayout(a);
        l.setBackground(tondo(grigio, px(10)));
        l.setPadding(px(2), px(2), px(2), px(2));
        LinearLayout.LayoutParams m = new LinearLayout.LayoutParams(-1, -2);
        m.setMargins(px(16), px(4), px(16), px(14));
        TextView[] v = new TextView[nomi.length];
        Scelta mostra = quale -> {
            for (int i = 0; i < v.length; i++) {
                v[i].setBackground(i == quale ? tondo(rilievo, px(8)) : null);
                v[i].setTypeface(i == quale ? medio : normale);
                v[i].setSelected(i == quale);
            }
        };
        for (int i = 0; i < nomi.length; i++) {
            int quale = i;
            v[i] = scritta(l, nomi[i], 14, normale, testo);
            v[i].setGravity(Gravity.CENTER);
            v[i].setPadding(0, px(9), 0, px(9));
            v[i].setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
            v[i].setOnClickListener(x -> {
                mostra.scelto(quale);
                s.scelto(quale);
            });
        }
        mostra.scelto(scelto);
        scheda.addView(l, m);
        return mostra;
    }

    /** Pulsante largo: pieno per l'azione principale, tenue per l'altra. */
    TextView pulsante(LinearLayout l, String nome, boolean pieno, Runnable r) {
        TextView t = scritta(l, nome, 17, medio, pieno ? Color.WHITE : blu);
        t.setGravity(Gravity.CENTER);
        t.setPadding(px(16), px(14), px(16), px(14));
        t.setBackground(premibile(tondo(pieno ? blu : grigio, px(14)), px(14)));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = px(10);
        t.setLayoutParams(p);
        t.setOnClickListener(v -> r.run());
        return t;
    }
}
