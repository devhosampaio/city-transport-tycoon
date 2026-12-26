import javax.sound.sampled.*;

/**
 * Trilha ambiente original sintetizada pelo próprio jogo.
 * Não depende de arquivos externos nem de bibliotecas adicionais.
 */
public final class BackgroundMusic {
    private static final int RATE = 22050;
    private static final int SECONDS = 16;
    private static Clip clip;
    private static boolean enabled = true;
    private BackgroundMusic() {}

    public static synchronized void start() {
        if (!enabled || (clip != null && clip.isRunning())) return;
        try {
            if (clip == null) {
                byte[] audio = criarTrilha();
                AudioFormat format = new AudioFormat(RATE, 16, 1, true, false);
                clip = AudioSystem.getClip();
                clip.open(format, audio, 0, audio.length);
                FloatControl volume = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
                volume.setValue(-13.0f);
            }
            clip.loop(Clip.LOOP_CONTINUOUSLY);
        } catch (Exception erro) {
            // A ausência de dispositivo de áudio não deve impedir o jogo de abrir.
            clip = null;
        }
    }

    public static synchronized void toggle() {
        enabled = !enabled;
        if (enabled) start();
        else if (clip != null) clip.stop();
    }

    public static synchronized boolean isEnabled() { return enabled; }

    private static byte[] criarTrilha() {
        int total = RATE * SECONDS;
        byte[] bruto = new byte[total * 2];
        // Progressão suave em Ré maior, com acordes longos e notas espaçadas.
        double[][] acordes = {
            {146.83, 185.00, 220.00}, {110.00, 146.83, 185.00},
            {123.47, 146.83, 196.00}, {98.00, 123.47, 164.81}
        };
        double[] melodia = {293.66, 369.99, 440.00, 369.99, 329.63, 293.66, 246.94, 293.66,
                            369.99, 440.00, 493.88, 440.00, 369.99, 329.63, 293.66, 329.63};
        for (int i = 0; i < total; i++) {
            double t = (double) i / RATE;
            int compasso = (int)(t / 4.0) % acordes.length;
            double pad = 0;
            for (int n = 0; n < 3; n++) {
                double fase = 2 * Math.PI * acordes[compasso][n] * t;
                pad += Math.sin(fase) * 0.10 + Math.sin(fase * 2.003) * 0.018;
            }
            double beat = t % 1.0;
            int nota = ((int)t) % melodia.length;
            double envelope = Math.exp(-beat * 3.2) * Math.min(1.0, beat * 18.0);
            double pluck = Math.sin(2 * Math.PI * melodia[nota] * t) * envelope * 0.13;
            double baixo = Math.sin(2 * Math.PI * acordes[compasso][0] * 0.5 * t) * 0.09;
            // Sem fade de entrada/saída: a trilha mantém volume constante.
            double amostra = Math.max(-0.85, Math.min(0.85, pad + pluck + baixo));
            short valor = (short)(amostra * 32767);
            bruto[i * 2] = (byte)(valor & 0xff);
            bruto[i * 2 + 1] = (byte)((valor >>> 8) & 0xff);
        }

        // Crossfade circular curto: mistura o fim com o começo e remove as
        // duas pontas originais. Assim o áudio termina já conectado ao início,
        // sem um fade-out audível nem um salto quando o Clip reinicia.
        int cruzamento = RATE / 2;
        int amostras = total - cruzamento;
        byte[] loop = new byte[amostras * 2];
        int inicio = cruzamento;
        for (int i = 0; i < amostras; i++) {
            double valor;
            if (i < total - 2 * cruzamento) {
                int origem = (inicio + i) * 2;
                short amostra = (short)((bruto[origem] & 0xff) | (bruto[origem + 1] << 8));
                valor = amostra;
            } else {
                int k = i - (total - 2 * cruzamento);
                double proporcao = (double) k / (cruzamento - 1);
                int cauda = (total - cruzamento + k) * 2;
                int inicioAudio = k * 2;
                short a = (short)((bruto[cauda] & 0xff) | (bruto[cauda + 1] << 8));
                short b = (short)((bruto[inicioAudio] & 0xff) | (bruto[inicioAudio + 1] << 8));
                valor = a * (1.0 - proporcao) + b * proporcao;
            }
            short amostra = (short)Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, Math.round(valor)));
            loop[i * 2] = (byte)(amostra & 0xff);
            loop[i * 2 + 1] = (byte)((amostra >>> 8) & 0xff);
        }
        return loop;
    }
}