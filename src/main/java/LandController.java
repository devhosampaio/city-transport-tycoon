import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Regras e cálculos relacionados aos terrenos e à malha viária. */
public final class LandController {
    private LandController() {}

    public static LinhaPropria.Bloco bloco(LinhaPropria.Pt ponto) {
        return new LinhaPropria.Bloco(
                (int) Math.floor(ponto.x() / LinhaPropria.T),
                (int) Math.floor(ponto.y() / LinhaPropria.T));
    }

    public static double preco(LinhaPropria.Estado estado) {
        return Math.round(5000 * Math.pow(1.4, Math.max(0, estado.blocos.size() - 1)));
    }

    public static boolean vizinho(LinhaPropria.Estado estado, LinhaPropria.Bloco bloco) {
        return estado.blocos.stream().anyMatch(outro ->
                Math.max(Math.abs(outro.i() - bloco.i()), Math.abs(outro.j() - bloco.j())) == 1);
    }

    public static LinhaPropria.Pt maisPerto(
            Map<LinhaPropria.Pt, List<LinhaPropria.Pt>> grafo, LinhaPropria.Pt ponto) {
        return grafo.keySet().stream()
                .min(Comparator.comparingDouble(ponto::dist)).orElse(null);
    }
}
