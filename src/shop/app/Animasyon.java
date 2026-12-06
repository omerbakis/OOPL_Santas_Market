package shop.app;

import static shop.ui.Language.msg;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Renders the SANTA'S MARKET cart, checkout and receipt as animated terminal scenes. */
public final class Animasyon {

    // ---------- AYARLAR ----------

    /** Market name. */
    private static final String APP_ADI = "SANTA'S MARKET";

    /** Scene width in columns. */
    private static final int W = 70;            // sahne genisligi (sutun)
    /** Height of the model viewport. */
    private static final int ROWS = 14;         // 3D sahne yuksekligi (satir)
    /** Height in half-block pixels. */
    private static final int PH = ROWS * 2;     // 3D sahne yuksekligi (piksel = yarim satir)
    /** Caption area height. */
    private static final int BELOW = 9;         // sahnenin altindaki alan (baslik, cubuk...)
    /** Total frame height. */
    private static final int H = ROWS + BELOW;

    /** Loading position. */
    private static final int LOAD_X = 2;        // sepetin urun yukledigi yer (3D alanin sol kenari)
    /** Checkout position. */
    private static final int STOP_X = 15;       // sepetin kasada durdugu yer
    /** Cart viewport width. */
    private static final int REG_W = 32;        // sepet alani (sutun)
    /** Checkout viewport origin. */
    private static final int KASA_OX = 44;      // kasa alani: baslangic sutunu
    /** Checkout viewport width. */
    private static final int KASA_PW = 26;      //             genislik (sutun)

    /** Projection scale. */
    private static final double SCALE = 8.5;                // 1 birim = 8.5 piksel (piksel kare)
    /** Vertical projection center. */
    private static final double PY_C = 17.8;                // modelin dikey konumu (piksel)
    /** Camera pitch. */
    private static final double PITCH = Math.toRadians(22); // kameranin yukaridan bakis acisi
    /** Initial cart rotation. */
    private static final double YAW0 = 25;                  // normal durus acisi (derece)
    /** Initial product height. */
    private static final double DROP_START = 2.9;           // urunlerin dusmeye basladigi yukseklik
    /** Model rotation center. */
    private static final double[] CEN = {0, 0.95, 0};       // donme merkezi

    /** Product positions along the cart. */
    private static final double[] ITEM_X = {-0.62, 0.0, 0.62};
    /** Product depths. */
    private static final double[] ITEM_Z = {-0.12, 0.10, -0.08};

    /** Sample item prices. */
    private static final String[] FIYAT = {"12.50", "18.00", "12.00"};
    /** Progress bar palette. */
    private static final int[] GRAD = {196, 202, 208, 214, 220, 226, 190, 154, 118, 82, 46};   // cubuk renk gecisi
    /** Logo highlight palette. */
    private static final int[] GOKKUSAGI = {196, 208, 226, 46, 39, 129};

    /** Vertical color gradients for the logo lettering. */
    private static final int[][] BASLIK_RENK = {
        {217, 210, 203, 196, 124},   // kirmizi
        {223, 216, 208, 202, 166},   // turuncu
        {229, 228, 226, 220, 178},   // sari
        {157, 118, 46, 34, 28},      // yesil
        {159, 117, 39, 33, 27}       // mavi
    };

    // Fis satirlari (14 karakter)
    /** Builds the sample receipt.
     * @return localized receipt lines */
    private static String[] receipt() {
        return new String[]{
            "SANTA'S MARKET",
            "--------------",
            msg("Elma     12.50", "Apple    12.50"),
            msg("Süt      18.00", "Milk     18.00"),
            msg("Ekmek    12.00", "Bread    12.00"),
            "--------------",
            msg("TOPLAM   42.50", "TOTAL    42.50")
        };
    }

    // renk rampalari (koyudan aciga):
    // 0 sepet, 1 koyu, 2 turuncu, 3 elma, 4 sut, 5 ekmek, 6 gumus, 7 yesil, 8 kasa, 9 ekmek kabugu, 10 gri
    /** Surface shading palettes. */
    private static final int[][] RAMP = {
        {19, 25, 26, 32, 33, 39, 45, 81},
        {233, 235, 237, 239, 241, 243, 245, 247},
        {94, 130, 166, 172, 208, 209, 215, 216},
        {52, 88, 124, 160, 196, 203, 210, 217},
        {19, 20, 26, 27, 33, 39, 45, 51},
        {94, 136, 178, 184, 220, 221, 227, 229},
        {240, 242, 245, 248, 250, 252, 254, 255},
        {22, 28, 34, 40, 46, 82, 118, 154},
        {53, 89, 90, 96, 132, 133, 139, 175},
        {52, 94, 130, 136, 172, 173, 179, 180},
        {236, 238, 240, 242, 244, 246, 248, 250}
    };

    // Kutular: x0, y0, z0, x1, y1, z1, rampa
    /** Cart box primitives. */
    private static final double[][] SEPET_KUTU = {
        {-1.30, 0.38, -0.66, 1.30, 0.48, 0.66, 0},     // taban
        {-1.26, 0.30, -0.08, 1.24, 0.38, 0.08, 6},     // alt sasi
        {-1.16, 0.30, -0.66, -1.04, 0.38, 0.66, 6},
        {1.00, 0.30, -0.66, 1.12, 0.38, 0.66, 6},
        {1.20, 0.48, -0.66, 1.32, 0.92, 0.66, 0},      // on duvar
        {-1.32, 0.48, -0.66, -1.20, 0.92, 0.66, 0},    // arka duvar
        {-1.32, 0.48, 0.54, 1.32, 0.92, 0.66, 0},      // sag duvar
        {-1.32, 0.48, -0.66, 1.32, 0.92, -0.54, 0},    // sol duvar
        {-1.36, 0.88, 0.50, 1.36, 0.98, 0.70, 6},      // ust cerceve
        {-1.36, 0.88, -0.70, 1.36, 0.98, -0.50, 6},
        {1.16, 0.88, -0.70, 1.36, 0.98, 0.70, 6},
        {-1.36, 0.88, -0.70, -1.16, 0.98, 0.70, 6},
        {-1.56, 0.50, 0.48, -1.38, 1.95, 0.66, 2},     // sap diregi
        {-1.56, 0.50, -0.66, -1.38, 1.95, -0.48, 2},
        {-1.62, 1.82, -0.72, -1.34, 2.00, 0.72, 2}     // sap cubugu
    };
    // Kureler: cx, cy, cz, yaricap, rampa
    /** Cart wheel primitives. */
    private static final double[][] SEPET_KURE = {
        {-1.10, 0.27, 0.62, 0.27, 1}, {-1.10, 0.27, -0.62, 0.27, 1},
        {1.05, 0.27, 0.62, 0.27, 1}, {1.05, 0.27, -0.62, 0.27, 1}
    };

    // ---------- DURUM ----------

    /** Terminal output. */
    private static PrintStream out = System.out;
    /** Text layer. */
    private static final char[][] ch = new char[H][W];      // yazi katmani
    /** Foreground colors. */
    private static final int[][] fg = new int[H][W];
    /** Background colors. */
    private static final int[][] bg = new int[H][W];        // -1 varsayilan, -2 pikselden al
    /** Text opacity mask. */
    private static final boolean[][] tx = new boolean[H][W];
    /** Model pixel colors. */
    private static final int[][] px = new int[PH][W];       // piksel katmani (3D sahne)

    /** Localized sample receipt. */
    private static String[] receiptLines;
    /** Cart position and animation counters. */
    private static int cartX, phase, fill, fisSatir, dusen, kare;
    /** Product height and cart angle. */
    private static double dropY, yaw;
    /** Logo and progress counters. */
    private static int titleHarf, flash, shimmer, barDolu, barToplam;
    /** Register and caption text. */
    private static String fiyat, mesaj, slogan, barEtiket, veda;
    /** Scanner and motion flags. */
    private static boolean bip, hareket;
    static {
        Runtime.getRuntime().addShutdownHook(new Thread(Animasyon::bitir));
    }

    /** Prevents instantiation. */
    private Animasyon() {}

    // ---------- HAZIRLIK ----------

    /** Clears the screen and hides the cursor. */
    public static void init() {
        out = new PrintStream(System.out, false, StandardCharsets.UTF_8);
        out.print("\033[2J\033[H\033[?25l");   // ekrani temizle, imleci gizle
        out.flush();
    }

    /** Restores the cursor and default terminal colors. */
    public static void bitir() {
        out.print("\033[0m\033[?25h");          // renkleri sifirla, imleci geri getir
        out.flush();
    }

    /** Resets the scene and loads receipt text for the selected language. */
    private static void sifirla() {
        receiptLines = receipt();
        cartX = -REG_W; phase = 0; fill = 0; fisSatir = 0; dropY = 0; dusen = -1; yaw = YAW0;
        titleHarf = 0; flash = -1; shimmer = -1; barDolu = 0; barToplam = 0;
        fiyat = "0.00 TL"; mesaj = null; slogan = null; barEtiket = ""; veda = null;
        bip = false; hareket = false;
    }

    // ---------- ACILIS ----------

    /** Animates loading the cart and scanning the products. */
    public static void acilis() {
        long start = System.nanoTime();
        frameDeadline = start;
        sifirla();
        cartX = -REG_W + 2;
        ciz();

        // 1) Sepet soldan gelir
        git(LOAD_X);

        // 2) Urunler sepete duserken sepet kendi etrafinda 360 derece doner
        for (int u = 0; u < ITEM_X.length; u++) {
            dusen = u;
            for (int k = 0; k < 12; k++) {
                double f = k / 11.0;
                dropY = DROP_START - (DROP_START - 0.48) * f * f;   // yercekimi: giderek hizlanir
                yaw += 10;
                ciz();
                uyu(60);
            }
            dusen = -1;
            fill++;
            ciz();
        }
        yaw = YAW0;      // 3 x 12 x 10 = 360 derece, sepet basladigi acida
        ciz();
        uyu(150);

        // 3) Sepet kasaya gider
        git(STOP_X);

        // 4) Kasa urunleri okutur
        double toplam = 0;
        for (String f : FIYAT) {
            toplam += Double.parseDouble(f);
            fill--;
            bip = true;
            fiyat = String.format(Locale.US, "%.2f TL", toplam);
            ciz();
            uyu(380);
            bip = false;
            ciz();
            uyu(120);
        }

        // 5) Buyuk renkli baslik harf harf belirir
        for (int n = 1; n <= APP_ADI.length(); n++) {
            titleHarf = n;
            flash = n - 1;
            ciz();
            uyu(45);
        }
        flash = -1;
        slogan = msg("Taze ürünler  *  Hızlı alışveriş", "Fresh products  *  Fast shopping");
        ciz();
        uyu(250);

        // 6) Baslikta isik dalgasi gecer
        int x0 = (W - logoWidth()) / 2;
        for (shimmer = x0 - 2; shimmer <= x0 + logoWidth() + 2; shimmer += 4) {
            ciz();
            uyu(25);
        }
        shimmer = -1;

        // 7) Yukleme cubugu
        final int toplamAdim = 24;
        barToplam = toplamAdim;
        barEtiket = msg("Yükleniyor", "Loading");
        for (int i = 0; i <= toplamAdim; i++) {
            barDolu = i;
            phase++;
            ciz();
            uyu(40);
        }
        waitUntil(start + 9_000_000_000L);
    }

    // ---------- KAPANIS ----------

    /** Prints the animated receipt and sends the cart off screen. */
    public static void kapanis() {
        long start = System.nanoTime();
        frameDeadline = start;
        sifirla();
        cartX = STOP_X;
        fiyat = "42.50 TL";
        mesaj = msg("Teşekkürler, yine bekleriz!", "Thank you, visit again!");
        ciz();
        uyu(700);

        // 1) Kasa fisi satir satir yazdirir
        for (int k = 1; k <= receiptLines.length; k++) {
            fisSatir = k;
            ciz();
            uyu(220);
        }
        uyu(900);

        // 2) Fis alinir, sepet dolu halde duz devam edip sagdan cikar
        fisSatir = 0;
        fill = 3;
        ciz();
        uyu(300);

        final int toplamAdim = 24;
        barToplam = toplamAdim;
        barEtiket = msg("Kapanıyor", "Closing");
        hareket = true;
        while (cartX < W) {
            cartX += 2;
            phase++;
            barDolu = Math.max(0, toplamAdim * (W - cartX) / (W - STOP_X));
            ciz();
            uyu(60);
        }
        hareket = false;

        // 3) Kasa kapanir
        fiyat = msg("KAPALI", "CLOSED");
        mesaj = null;
        barToplam = 0;
        titleHarf = APP_ADI.length();
        veda = msg("Güle güle!", "Goodbye!");
        for (int frame = 0; frame < 10; frame++) {
            ciz();
            uyu(60);
        }
        waitUntil(start + 6_000_000_000L);
        out.print("\033[0m\033[2J\033[H");
        out.flush();
    }

    // ---------- HAREKET ----------

    /** Moves the cart towards the specified column.
     * @param hedef target column */
    private static void git(int hedef) {
        hareket = true;
        while (cartX != hedef) {
            int adim = Math.min(2, Math.abs(hedef - cartX));
            cartX += hedef > cartX ? adim : -adim;
            phase++;
            ciz();
            uyu(70);
        }
        hareket = false;
        ciz();
    }

    // ---------- CIZIM ----------

    /** Composes the scene and its captions. */
    private static void ciz() {
        kare++;
        for (int r = 0; r < H; r++) {
            Arrays.fill(ch[r], ' ');
            Arrays.fill(fg[r], -1);
            Arrays.fill(bg[r], -1);
            Arrays.fill(tx[r], false);
        }
        for (int r = 0; r < PH; r++) Arrays.fill(px[r], -1);

        arkaPlan();
        // kasa golgesi
        for (int c = KASA_OX + 1; c < W - 1; c++) px[PH - 2][c] = 236;

        // kasa (3D) ve uzerindeki yazilar
        List<double[]> kk = new ArrayList<>(), ks = new ArrayList<>();
        kasaModel(kk);
        isinla(kk, ks, KASA_OX, KASA_PW, YAW0);
        kasaYazilari();

        // sepet
        if (cartX > -REG_W) {
            if (hareket) {                                // hiz cizgileri
                yaz(ROWS - 5, cartX + 1, "~~", 245);
                yaz(ROWS - 4, cartX - 1, "~~~", 240);
                yaz(ROWS - 3, cartX + 1, "~~", 245);
            }
            for (int c = cartX + 4; c < cartX + REG_W - 4; c++) {
                if (c >= 0 && c < W) px[PH - 2][c] = 236;   // golge
            }
            List<double[]> k = new ArrayList<>(Arrays.asList(SEPET_KUTU));
            List<double[]> s = new ArrayList<>(Arrays.asList(SEPET_KURE));
            for (int i = 0; i < fill; i++) urun(i, 0.48, k, s);       // sepetteki urunler
            if (dusen >= 0) urun(dusen, dropY, k, s);                 // dusen urun
            isinla(k, s, cartX, REG_W, yaw);
        }

        baslikCiz();
        mesajCiz();
        barCiz();
        if (veda != null) {
            int x0 = (W - veda.length()) / 2;
            for (int i = 0; i < veda.length(); i++) nokta(ROWS + 7, x0 + i, veda.charAt(i), GOKKUSAGI[i % GOKKUSAGI.length]);
        }

        yazdir();
    }

    /** String light and ornament colors. */
    private static final int[] IPLIK = {196, 226, 46, 39, 201};          // isik zinciri renkleri
    /** Draws the lights, tree and pavement behind the cart and till. */
    private static void arkaPlan() {
        // isik zinciri: iki sarkik tel, yanip sonen ampuller
        for (int c = 0; c < W; c++) {
            int y = 1 + (int) Math.round(2.2 * Math.sin(Math.PI * (c % 35) / 35.0));
            px[y][c] = 238;
            if (c % 6 == 2) {
                int renk = IPLIK[(c / 6 + kare / 3) % IPLIK.length];
                px[y + 1][c] = ((kare / 3 + c) % 5 == 0) ? 240 : renk;       // ampul yanip soner
            }
        }

        drawChristmasTree();

        // tas dosemeli zemin
        for (int c = 0; c < W; c++) {
            int kayma = hareket ? cartX : 0;
            px[PH - 2][c] = Math.floorMod(c + kayma, 6) < 5 ? 244 : 240;
            px[PH - 1][c] = Math.floorMod(c + kayma + 3, 6) < 5 ? 238 : 236;
        }
    }

    /** Sets a visible background pixel.
     * @param r pixel row
     * @param c pixel column
     * @param renk palette index */
    private static void pik(int r, int c, int renk) {
        if (r >= 0 && r < PH - 2 && c >= 0 && c < W) px[r][c] = renk;
    }


    /** Draws a three-tier fir with a gold star and blinking ornaments beside the till. */
    private static void drawChristmasTree() {
        int center = W - 6;
        for (int row = 20; row <= 25; row++) {
            pik(row, center, 94);
            pik(row, center + 1, 94);
        }
        for (int tier = 0; tier < 3; tier++) {
            int top = 7 + tier * 4;
            for (int row = 0; row < 5 + tier; row++) {
                int radius = (row + tier) / 2;
                for (int x = -radius; x <= radius; x++) {
                    int color = x < 0 ? 29 : 22;
                    if (row >= 2 && Math.floorMod(x + row + tier, 5) == 0) {
                        color = IPLIK[(tier + row + kare / 5) % IPLIK.length];
                    }
                    pik(top + row, center + x, color);
                }
            }
        }
        pik(5, center, 226);
        for (int x = -1; x <= 1; x++) pik(6, center + x, 220);
        pik(7, center, 226);
    }

    /** Writes the frame using ANSI colors and half-block characters. */
    private static void yazdir() {
        StringBuilder sb = new StringBuilder("\033[H");
        for (int r = 0; r < H; r++) {
            int curF = -9, curB = -9;
            for (int c = 0; c < W; c++) {
                int f = -1, b = -1;
                char k = ' ';
                if (tx[r][c]) {
                    k = ch[r][c];
                    f = fg[r][c];
                    b = bg[r][c];
                    if (b == -2) b = r < ROWS ? (px[2 * r][c] >= 0 ? px[2 * r][c] : px[2 * r + 1][c]) : -1;
                } else if (r < ROWS) {
                    int t = px[2 * r][c], u = px[2 * r + 1][c];
                    if (t >= 0 && t == u) { k = '\u2588'; f = t; }
                    else if (t >= 0 && u < 0) { k = '\u2580'; f = t; }
                    else if (t < 0 && u >= 0) { k = '\u2584'; f = u; }
                    else if (t >= 0) { k = '\u2580'; f = t; b = u; }
                }
                if (f != curF || b != curB) {
                    sb.append("\033[0m");
                    if (f >= 0) sb.append("\033[38;5;").append(f).append('m');
                    if (b >= 0) sb.append("\033[48;5;").append(b).append('m');
                    curF = f;
                    curB = b;
                }
                sb.append(k);
            }
            sb.append("\033[0m\033[K\n");
        }
        out.print(sb);
        out.flush();
    }

    // ---------- URUNLER (3D) ----------

    // i: 0 elma, 1 sut kutusu, 2 ekmek. y0: urunun alt noktasi
    /** Adds the selected product to the cart geometry.
     * @param i product index
     * @param y0 base height
     * @param k glyph or box geometry
     * @param s text or sphere geometry */
    private static void urun(int i, double y0, List<double[]> k, List<double[]> s) {
        double x = ITEM_X[i], z = ITEM_Z[i];
        if (i == 0) {                                        // elma
            s.add(new double[]{x, y0 + 0.33, z, 0.33, 3});
            k.add(new double[]{x - 0.03, y0 + 0.62, z - 0.03, x + 0.03, y0 + 0.76, z + 0.03, 2});     // sap
            k.add(new double[]{x + 0.03, y0 + 0.66, z - 0.04, x + 0.20, y0 + 0.73, z + 0.04, 7});     // yaprak
        } else if (i == 1) {                                 // sut kutusu
            k.add(new double[]{x - 0.22, y0, z - 0.20, x + 0.22, y0 + 0.64, z + 0.20, 4});
            k.add(new double[]{x - 0.22, y0 + 0.64, z - 0.20, x + 0.22, y0 + 0.72, z + 0.20, 6});     // beyaz ust
            k.add(new double[]{x - 0.08, y0 + 0.72, z - 0.06, x + 0.12, y0 + 0.80, z + 0.06, 3});     // kirmizi kapak
        } else {                                             // ekmek
            k.add(new double[]{x - 0.32, y0, z - 0.18, x + 0.32, y0 + 0.40, z + 0.18, 5});
            k.add(new double[]{x - 0.27, y0 + 0.40, z - 0.14, x + 0.27, y0 + 0.54, z + 0.14, 9});     // ust kabuk
        }
    }

    // ---------- KASA (3D) ----------

    /** Register display position. */
    private static final double[] KASA_DISPLAY = {-0.62, 1.28, -0.30};   // ekran yazisinin merkezi
    /** Register label position. */
    private static final double[] KASA_ETIKET = {-0.2, 0.42, 0.46};        // msg("KASA 1", "TILL 1") yazisinin merkezi
    /** Receipt printer position. */
    private static final double[] KASA_YAZICI = {0.69, 1.26, 0.0};        // fis cikis yeri

    /** Builds the checkout counter and scanner geometry.
     * @param k glyph or box geometry */
    private static void kasaModel(List<double[]> k) {
        k.add(new double[]{-1.30, 0.00, -0.45, 0.90, 0.78, 0.45, 8});       // govde
        k.add(new double[]{-1.36, 0.78, -0.52, 0.96, 0.84, 0.52, 6});       // tezgah ustu
        k.add(new double[]{-1.30, 0.84, -0.34, 0.05, 0.88, 0.34, 10});      // bant
        k.add(new double[]{-1.30, 0.88, 0.34, 0.05, 0.98, 0.40, 6});        // bant kenari
        k.add(new double[]{-1.30, 0.88, -0.40, 0.05, 0.98, -0.34, 6});
        k.add(new double[]{0.18, 0.84, -0.20, 0.50, 0.87, 0.20, bip ? 3 : 4});   // tarayici cami (okutunca kirmizi)
        k.add(new double[]{0.42, 0.84, -0.38, 0.90, 1.12, 0.38, 1});        // yazar kasa
        k.add(new double[]{0.52, 1.12, -0.30, 0.86, 1.26, 0.30, 6});        // fis yazicisi
        k.add(new double[]{0.22, 0.84, 0.30, 0.38, 0.92, 0.46, 1});         // kart okuyucu
        k.add(new double[]{-1.24, 0.98, -0.40, -1.18, 1.10, -0.34, 6});     // ekran diregi
        k.add(new double[]{-0.06, 0.98, -0.40, 0.00, 1.10, -0.34, 6});
        k.add(new double[]{-1.28, 1.10, -0.38, 0.04, 1.46, -0.30, 1});      // ekran
        k.add(new double[]{-1.28, 1.46, -0.38, 0.04, 1.50, -0.30, 2});      // ekran ust seridi
    }

    /** Projects register labels and receipt text onto the scene. */
    private static void kasaYazilari() {
        // ekran: fiyat
        int[] p = proje(KASA_DISPLAY[0], KASA_DISPLAY[1], KASA_DISPLAY[2], KASA_OX, KASA_PW, YAW0);
        String f = merkez(fiyat, 10);
        int renk = fiyat.equals(msg("KAPALI", "CLOSED")) ? 196 : bip ? 226 : 46;
        yazBg(p[1] / 2, p[0] - 5, f, renk, 22);
        // govde etiketi
        int[] e = proje(KASA_ETIKET[0], KASA_ETIKET[1], KASA_ETIKET[2], KASA_OX, KASA_PW, YAW0);
        yazPx(e[1] / 2, e[0] - 3, msg("KASA 1", "TILL 1"), 214);
        // fis yazicisinin ustu
        int[] y = proje(KASA_YAZICI[0], KASA_YAZICI[1], KASA_YAZICI[2], KASA_OX, KASA_PW, YAW0);
        int satir = y[1] / 2 - 1;
        if (bip) yaz(satir - 1, y[0] - 4, kare % 2 == 0 ? msg("* BİP! *", "* BEEP *") : msg("+ BİP! +", "+ BEEP +"), 226);
        // fis
        for (int k = 0; k < fisSatir; k++) {
            int r = satir - fisSatir + 1 + k;
            int renkF = (k == 0) ? 160 : (k == receiptLines.length - 1) ? 16 : 238;
            yazBg(r, y[0] - 7, receiptLines[k], renkF, 255);
        }
    }

    // ---------- 3D MOTOR (ray casting) ----------

    /** Transforms a point to model coordinates.
     * @param x horizontal coordinate
     * @param y vertical coordinate
     * @param z depth coordinate
     * @param ca yaw cosine
     * @param sa yaw sine
     * @param cp pitch cosine
     * @param sp pitch sine
     * @return model coordinates */
    private static double[] modele(double x, double y, double z, double ca, double sa, double cp, double sp) {
        double y1 = y * cp + z * sp;
        double z1 = -y * sp + z * cp;
        return new double[]{x * ca - z1 * sa, y1, x * sa + z1 * ca};
    }

    // Model noktasini {sutun, piksel satiri} olarak ekrana yansitir
    /** Projects a model point onto the screen.
     * @param x horizontal coordinate
     * @param y vertical coordinate
     * @param z depth coordinate
     * @param ox horizontal origin
     * @param pw projection width
     * @param yawDeg rotation in degrees
     * @return screen coordinates */
    private static int[] proje(double x, double y, double z, int ox, int pw, double yawDeg) {
        double a = Math.toRadians(yawDeg), ca = Math.cos(a), sa = Math.sin(a);
        double cp = Math.cos(PITCH), sp = Math.sin(PITCH);
        double mx = x - CEN[0], my = y - CEN[1], mz = z - CEN[2];
        double x1 = mx * ca + mz * sa;
        double z1 = -mx * sa + mz * ca;
        double vy = my * cp - z1 * sp;
        return new int[]{(int) Math.round(ox + pw / 2.0 + x1 * SCALE), (int) Math.round(PY_C - vy * SCALE)};
    }

    /** Ray casts the model onto the pixel layer.
     * @param kutular box geometry
     * @param kureler sphere geometry
     * @param ox horizontal origin
     * @param pw projection width
     * @param yawDeg rotation in degrees */
    private static void isinla(List<double[]> kutular, List<double[]> kureler, int ox, int pw, double yawDeg) {
        double a = Math.toRadians(yawDeg);
        double ca = Math.cos(a), sa = Math.sin(a), cp = Math.cos(PITCH), sp = Math.sin(PITCH);
        double[] d = modele(0, 0, -1, ca, sa, cp, sp);                                   // bakis yonu
        double ln = Math.sqrt(0.35 * 0.35 + 0.85 * 0.85 + 0.45 * 0.45);
        double[] L = modele(-0.35 / ln, 0.85 / ln, 0.45 / ln, ca, sa, cp, sp);          // isik yonu

        for (int j = 0; j < PH; j++) {
            for (int i = 0; i < pw; i++) {
                int sx = ox + i;
                if (sx < 0 || sx >= W) continue;
                double vx = (i + 0.5 - pw / 2.0) / SCALE;
                double vy = (PY_C - (j + 0.5)) / SCALE;
                double[] o = modele(vx, vy, 8, ca, sa, cp, sp);
                o[0] += CEN[0]; o[1] += CEN[1]; o[2] += CEN[2];

                double enYakin = 1e9;
                double[] n = null;
                int rampa = 0;

                for (double[] b : kutular) {
                    double tmin = -1e9, tmax = 1e9;
                    int eksen = -1, isaret = 0;
                    boolean kacti = false;
                    for (int k = 0; k < 3; k++) {
                        double lo = b[k], hi = b[k + 3];
                        if (Math.abs(d[k]) < 1e-9) {
                            if (o[k] < lo || o[k] > hi) { kacti = true; break; }
                            continue;
                        }
                        double t1 = (lo - o[k]) / d[k], t2 = (hi - o[k]) / d[k];
                        int s = -1;
                        if (t1 > t2) { double tt = t1; t1 = t2; t2 = tt; s = 1; }
                        if (t1 > tmin) { tmin = t1; eksen = k; isaret = s; }
                        if (t2 < tmax) tmax = t2;
                    }
                    if (kacti || tmin > tmax || tmax < 0 || tmin >= enYakin) continue;
                    enYakin = tmin;
                    n = new double[3];
                    n[eksen] = isaret;
                    rampa = (int) b[6];
                }

                for (double[] k : kureler) {
                    double[] oc = {o[0] - k[0], o[1] - k[1], o[2] - k[2]};
                    double bq = oc[0] * d[0] + oc[1] * d[1] + oc[2] * d[2];
                    double c = oc[0] * oc[0] + oc[1] * oc[1] + oc[2] * oc[2] - k[3] * k[3];
                    double disc = bq * bq - c;
                    if (disc < 0) continue;
                    double t = -bq - Math.sqrt(disc);
                    if (t < 0 || t >= enYakin) continue;
                    enYakin = t;
                    n = new double[]{(oc[0] + d[0] * t) / k[3], (oc[1] + d[1] * t) / k[3], (oc[2] + d[2] * t) / k[3]};
                    rampa = (int) k[4];
                }

                if (n == null) continue;
                double isik = Math.max(0, n[0] * L[0] + n[1] * L[1] + n[2] * L[2]);
                int kademe = Math.min(7, (int) ((0.30 + 0.70 * isik) * 8));
                px[j][sx] = RAMP[rampa][kademe];
                tx[j / 2][sx] = false;       // onundeki yazilari kapat
            }
        }
    }

    // ---------- METIN KATMANI ----------

    /** Measures the lettering including single-column gaps.
     * @return width of the complete logo in terminal columns */
    private static int logoWidth() {
        int width = APP_ADI.length() - 1;
        for (char letter : APP_ADI.toCharArray()) width += glif(letter)[0].length();
        return width;
    }

    /** Draws the illuminated SANTA'S MARKET logo. */
    private static void baslikCiz() {
        if (titleHarf > 0) {
            int n = APP_ADI.length();
            int letterX = (W - logoWidth()) / 2;
            for (int i = 0; i < Math.min(titleHarf, n); i++) {
                String[] g = glif(APP_ADI.charAt(i));
                for (int r = 0; r < 5; r++) {
                    int renk = (i == flash) ? 231 : BASLIK_RENK[i % BASLIK_RENK.length][r];
                    for (int c = 0; c < g[r].length(); c++) {
                        char k = g[r].charAt(c);
                        if (k == ' ') continue;
                        int col = letterX + c;
                        int renkSon = (shimmer >= 0 && Math.abs(col - shimmer) <= 1) ? 231 : renk;
                        nokta(ROWS + 1 + r, col, k == '#' ? '\u2588' : k, renkSon);
                    }
                }
                letterX += g[0].length() + 1;
            }
        }
        if (slogan != null) ortala(ROWS + 6, slogan, 245);
    }

    /** Draws the farewell message. */
    private static void mesajCiz() {
        if (mesaj == null) return;
        int x0 = (W - 32) / 2;
        yaz(ROWS + 1, x0, "\u2554" + "\u2550".repeat(30) + "\u2557", 213);
        yaz(ROWS + 2, x0, "\u2551" + " ".repeat(30) + "\u2551", 213);
        yaz(ROWS + 3, x0, "\u255a" + "\u2550".repeat(30) + "\u255d", 213);
        yaz(ROWS + 2, x0 + 1, merkez(mesaj, 30), 231);
    }

    /** Draws the progress indicator. */
    private static void barCiz() {
        if (barToplam <= 0) return;
        int satir = ROWS + 7;
        int x0 = (W - (barToplam + 2)) / 2;
        nokta(satir, x0, '[', 245);
        nokta(satir, x0 + barToplam + 1, ']', 245);
        for (int i = 0; i < barToplam; i++) {
            if (i < barDolu) nokta(satir, x0 + 1 + i, '\u2588', GRAD[i * GRAD.length / barToplam]);
            else nokta(satir, x0 + 1 + i, '\u2591', 238);
        }
        char donen = "|/-\\".charAt((kare / 2) % 4);
        ortala(satir + 1, donen + " " + (barDolu * 100 / barToplam) + "% " + barEtiket, 231);
    }

    // ---------- CIZIM YARDIMCILARI ----------

    /** Checks whether a text cell lies inside the scene.
     * @param r row
     * @param c column or letter
     * @return true for a visible cell */
    private static boolean ok(int r, int c) {
        return r >= 0 && r < H && c >= 0 && c < W;
    }

    /** Paints a single text cell.
     * @param r row
     * @param c column or letter
     * @param k glyph or box geometry
     * @param renk foreground color */
    private static void nokta(int r, int c, char k, int renk) {
        if (!ok(r, c)) return;
        ch[r][c] = k;
        fg[r][c] = renk;
        bg[r][c] = -1;
        tx[r][c] = true;
    }

    /** Draws text in the selected color.
     * @param r row
     * @param c column or letter
     * @param s text or sphere geometry
     * @param renk foreground color */
    private static void yaz(int r, int c, String s, int renk) {
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) != ' ') nokta(r, c + i, s.charAt(i), renk);
        }
    }

    // yazi + sabit arka plan rengi (bosluklar dahil)
    /** Draws text on an opaque background.
     * @param r row
     * @param c column or letter
     * @param s text or sphere geometry
     * @param renk foreground color
     * @param arka background color */
    private static void yazBg(int r, int c, String s, int renk, int arka) {
        for (int i = 0; i < s.length(); i++) {
            if (!ok(r, c + i)) continue;
            nokta(r, c + i, s.charAt(i), renk);
            bg[r][c + i] = arka;
        }
    }

    // yazi + arka plan olarak altindaki 3D rengi kullan
    /** Draws text over the pixel layer.
     * @param r row
     * @param c column or letter
     * @param s text or sphere geometry
     * @param renk foreground color */
    private static void yazPx(int r, int c, String s, int renk) {
        for (int i = 0; i < s.length(); i++) {
            if (!ok(r, c + i) || s.charAt(i) == ' ') continue;
            nokta(r, c + i, s.charAt(i), renk);
            bg[r][c + i] = -2;
        }
    }

    /** Draws centered text.
     * @param r row
     * @param s text or sphere geometry
     * @param renk foreground color */
    private static void ortala(int r, String s, int renk) {
        yaz(r, (W - s.length()) / 2, s, renk);
    }

    /** Returns the bitmap rows for a logo letter.
     * @param c column or letter
     * @return bitmap rows */
    private static String[] glif(char c) {
        switch (c) {
            case 'S': return new String[]{" ###", "#   ", " ## ", "   #", "### "};
            case 'A': return new String[]{" ## ", "#  #", "####", "#  #", "#  #"};
            case 'N': return new String[]{"#  #", "## #", "# ##", "#  #", "#  #"};
            case 'T': return new String[]{"#####", "  #  ", "  #  ", "  #  ", "  #  "};
            case '\'': return new String[]{"#", "#", " ", " ", " "};
            case ' ': return new String[]{"  ", "  ", "  ", "  ", "  "};
            case 'M': return new String[]{"#   #", "## ##", "# # #", "#   #", "#   #"};
            case 'R': return new String[]{"### ", "#  #", "### ", "# # ", "#  #"};
            case 'K': return new String[]{"#  #", "# # ", "##  ", "# # ", "#  #"};
            case 'E': return new String[]{"####", "#   ", "### ", "#   ", "####"};
            default:  return new String[]{"#####", "#   #", "# " + c + " #", "#   #", "#####"};
        }
    }

    /** Centers text within a fixed width.
     * @param s text or sphere geometry
     * @param w field width
     * @return centered text */
    private static String merkez(String s, int w) {
        int bosluk = w - s.length();
        if (bosluk <= 0) return s;
        int sol = bosluk / 2;
        return " ".repeat(sol) + s + " ".repeat(bosluk - sol);
    }

    /** Scheduled end of the current frame on the monotonic clock. */
    private static long frameDeadline;

    /** Waits for the next animation frame.
     * @param ms nominal frame delay in milliseconds */
    private static void uyu(int ms) {
        frameDeadline += ms * 1_000_000L;
        waitUntil(frameDeadline);
    }

    /** Holds the current image until its scheduled transition.
     * @param deadline time on the monotonic clock in nanoseconds */
    private static void waitUntil(long deadline) {
        try {
            java.util.concurrent.TimeUnit.NANOSECONDS.sleep(deadline - System.nanoTime());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
