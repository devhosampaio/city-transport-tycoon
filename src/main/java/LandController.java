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
        LinhaPropria.Pt melhor = null;
        LinhaPropria.Pt inicio = null;
        LinhaPropria.Pt fim = null;
        double menor = Double.POSITIVE_INFINITY;

        // Encontra o ponto projetado mais próximo em cada segmento real de rua.
        for (Map.Entry<LinhaPropria.Pt, List<LinhaPropria.Pt>> entrada : grafo.entrySet()) {
            LinhaPropria.Pt a = entrada.getKey();
            for (LinhaPropria.Pt b : entrada.getValue()) {
                double dx = b.x() - a.x();
                double dy = b.y() - a.y();
                double comprimento2 = dx * dx + dy * dy;
                if (comprimento2 == 0) continue;

                double t = ((ponto.x() - a.x()) * dx + (ponto.y() - a.y()) * dy) / comprimento2;
                t = Math.max(0, Math.min(1, t));
                LinhaPropria.Pt projetado = new LinhaPropria.Pt(a.x() + t * dx, a.y() + t * dy);
                double distancia = ponto.dist(projetado);
                if (distancia < menor) {
                    menor = distancia;
                    melhor = projetado;
                    inicio = a;
                    fim = b;
                }
            }
        }

        if (melhor == null) return null;
        // Insere o ponto de parada na malha para que o roteador consiga alcançá-lo.
        if (!melhor.equals(inicio) && !melhor.equals(fim)) {
            grafo.computeIfAbsent(melhor, k -> new java.util.ArrayList<>());
            if (!grafo.get(melhor).contains(inicio)) grafo.get(melhor).add(inicio);
            if (!grafo.get(melhor).contains(fim)) grafo.get(melhor).add(fim);
            if (!grafo.get(inicio).contains(melhor)) grafo.get(inicio).add(melhor);
            if (!grafo.get(fim).contains(melhor)) grafo.get(fim).add(melhor);
        }
        return melhor;
    }
}
