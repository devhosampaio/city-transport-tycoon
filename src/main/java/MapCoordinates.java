import java.util.Locale;
import org.w3c.dom.Document;

/** Converte coordenadas locais do mapa e solicita os dados geográficos. */
public final class MapCoordinates {
    private MapCoordinates() {}

    public static double latitude(LinhaPropria jogo, double y) {
        return jogo.s.lat + y / 111320;
    }

    public static double longitude(LinhaPropria jogo, double x) {
        return jogo.s.lon + x / (111320 * Math.cos(Math.toRadians(jogo.s.lat)));
    }

    public static String caixa(LinhaPropria jogo, LinhaPropria.Bloco bloco) {
        double sul = latitude(jogo, bloco.j() * LinhaPropria.T);
        double oeste = longitude(jogo, bloco.i() * LinhaPropria.T);
        double norte = latitude(jogo, (bloco.j() + 1) * LinhaPropria.T);
        double leste = longitude(jogo, (bloco.i() + 1) * LinhaPropria.T);
        return String.format(Locale.US, "(%.6f,%.6f,%.6f,%.6f)", sul, oeste, norte, leste);
    }

    public static Document baixar(String caixa) throws Exception {
        return MapService.baixarMapa(caixa);
    }
}
