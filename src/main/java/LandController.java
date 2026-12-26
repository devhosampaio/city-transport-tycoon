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
        LinhaPropria.Pt projecao = null, inicio = null, fim = null;
        double menor = Double.POSITIVE_INFINITY;
        double lado = 1;

        // Projeta o clique no segmento de rua mais próximo.
        for (Map.Entry<LinhaPropria.Pt, List<LinhaPropria.Pt>> entrada : grafo.entrySet()) {
            LinhaPropria.Pt a = entrada.getKey();
            for (LinhaPropria.Pt b : entrada.getValue()) {
                double dx = b.x() - a.x(), dy = b.y() - a.y();
                double comprimento2 = dx * dx + dy * dy;
                if (comprimento2 == 0) continue;
                double t = ((ponto.x() - a.x()) * dx + (ponto.y() - a.y()) * dy) / comprimento2;
                t = Math.max(0, Math.min(1, t));
                LinhaPropria.Pt candidato = new LinhaPropria.Pt(a.x() + t * dx, a.y() + t * dy);
                double distancia = ponto.dist(candidato);
                if (distancia < menor) {
                    menor = distancia;
                    projecao = candidato;
                    inicio = a;
                    fim = b;
                    double cruzado = dx * (ponto.y() - candidato.y()) - dy * (ponto.x() - candidato.x());
                    lado = cruzado < 0 ? -1 : 1;
                }
            }
        }
        if (projecao == null) return null;

        // Mantém o ponto viário conectado e cria a parada na calçada mais próxima.
        if (!grafo.containsKey(projecao)) {
            grafo.computeIfAbsent(projecao, k -> new java.util.ArrayList<>());
            if (!grafo.get(projecao).contains(inicio)) grafo.get(projecao).add(inicio);
            if (!grafo.get(projecao).contains(fim)) grafo.get(projecao).add(fim);
            if (!grafo.get(inicio).contains(projecao)) grafo.get(inicio).add(projecao);
            if (!grafo.get(fim).contains(projecao)) grafo.get(fim).add(projecao);
        }
        double dx = fim.x() - inicio.x(), dy = fim.y() - inicio.y();
        double comprimento = Math.hypot(dx, dy);
        if (comprimento == 0) return projecao;
        double deslocamento = 20.0;
        LinhaPropria.Pt calcada = new LinhaPropria.Pt(
                projecao.x() - lado * dy / comprimento * deslocamento,
                projecao.y() + lado * dx / comprimento * deslocamento);
        grafo.computeIfAbsent(calcada, k -> new java.util.ArrayList<>());
        if (!grafo.get(calcada).contains(projecao)) grafo.get(calcada).add(projecao);
        if (!grafo.get(projecao).contains(calcada)) grafo.get(projecao).add(calcada);
        return calcada;
    }
}
