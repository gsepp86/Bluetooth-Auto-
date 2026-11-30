package it.radiosmart.bluetoothauto;

/** Palette di colori selezionabili con il tasto "Tema". */
public final class Theme {

    public final String name;
    public final int bgTop;
    public final int bgBottom;
    public final int accent;
    public final int accent2;
    public final int text;
    public final int textDim;
    public final int panelFill;
    public final int panelStroke;

    private Theme(String name, int bgTop, int bgBottom, int accent, int accent2,
                  int text, int textDim, int panelFill, int panelStroke) {
        this.name = name;
        this.bgTop = bgTop;
        this.bgBottom = bgBottom;
        this.accent = accent;
        this.accent2 = accent2;
        this.text = text;
        this.textDim = textDim;
        this.panelFill = panelFill;
        this.panelStroke = panelStroke;
    }

    public static final Theme[] ALL = new Theme[]{
            new Theme("Blu", 0xFF071B33, 0xFF02060E, 0xFF4FD8FF, 0xFF1E6BFF,
                    0xFFFFFFFF, 0xFF9BBBD8, 0xCC0A1A30, 0xFF235079),
            new Theme("Rosso", 0xFF2A0710, 0xFF0A0206, 0xFFFF4D5E, 0xFFE0002A,
                    0xFFFFE9EC, 0xFFD89AA6, 0xCC2A0A12, 0xFF7A1F30),
            new Theme("Arancione", 0xFF2A1204, 0xFF0A0400, 0xFFFF8A3D, 0xFFF2530E,
                    0xFFFFF0E2, 0xFFDBA98A, 0xCC2A1408, 0xFF8A4212),
            new Theme("Ambra", 0xFF2A1704, 0xFF0A0500, 0xFFFFB347, 0xFFFF6A00,
                    0xFFFFF3E0, 0xFFD8B58A, 0xCC2A1A08, 0xFF7A4A16),
            new Theme("Giallo", 0xFF241F03, 0xFF0A0900, 0xFFFFD84D, 0xFFE0A800,
                    0xFFFFFBE2, 0xFFD6C68A, 0xCC241F06, 0xFF7A6A16),
            new Theme("Verde", 0xFF06251A, 0xFF010A06, 0xFF4CFFA6, 0xFF00B36B,
                    0xFFE8FFF4, 0xFF86CFAE, 0xCC072418, 0xFF1E6B4A),
            new Theme("Ciano", 0xFF05252A, 0xFF010A0C, 0xFF54F2E4, 0xFF00A6B8,
                    0xFFE4FFFD, 0xFF9ACFCC, 0xCC072428, 0xFF1E6670),
            new Theme("Viola", 0xFF170632, 0xFF05010C, 0xFFB97BFF, 0xFF6B2BFF,
                    0xFFF3ECFF, 0xFFB6A6D8, 0xCC170A30, 0xFF4A2B79),
            new Theme("Magenta", 0xFF2A0620, 0xFF0A0108, 0xFFFF5FC8, 0xFFD0008A,
                    0xFFFFE8F6, 0xFFD89AC0, 0xCC2A0A20, 0xFF7A1F58),
            new Theme("Acciaio", 0xFF151B22, 0xFF04070A, 0xFFCFE3EE, 0xFF7A93A6,
                    0xFFF4FAFF, 0xFFA8B8C4, 0xCC161E26, 0xFF4A5C6A)
    };
}
