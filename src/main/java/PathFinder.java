import java.util.*;

/**
 * Serviço responsável pelo cálculo de caminhos na malha viária.
 * Implementa Dijkstra sem alterar o grafo ou os dados da partida.
 */
public final class PathFinder {
    private PathFinder() {}

    public static List<LinhaPropria.Pt> caminho(
            Map<LinhaPropria.Pt, List<LinhaPropria.Pt>> grafo,
            LinhaPropria.Pt origem,
            LinhaPropria.Pt destino) {
        Map<LinhaPropria.Pt, Double> distancias = new HashMap<>();
        Map<LinhaPropria.Pt, LinhaPropria.Pt> anteriores = new HashMap<>();
        record No(LinhaPropria.Pt ponto, double distancia) {}

        PriorityQueue<No> fila = new PriorityQueue<>(Comparator.comparingDouble(No::distancia));
        distancias.put(origem, 0.0);
        fila.add(new No(origem, 0));

        while (!fila.isEmpty()) {
            No atual = fila.poll();
            if (atual.distancia() > distancias.getOrDefault(atual.ponto(), Double.MAX_VALUE)) continue;
            if (atual.ponto().equals(destino)) break;

            for (LinhaPropria.Pt vizinho : grafo.getOrDefault(atual.ponto(), List.of())) {
                double novaDistancia = atual.distancia() + atual.ponto().dist(vizinho);
                if (novaDistancia < distancias.getOrDefault(vizinho, Double.MAX_VALUE)) {
                    distancias.put(vizinho, novaDistancia);
                    anteriores.put(vizinho, atual.ponto());
                    fila.add(new No(vizinho, novaDistancia));
                }
            }
        }

        if (!distancias.containsKey(destino)) return null;
        LinkedList<LinhaPropria.Pt> caminho = new LinkedList<>();
        for (LinhaPropria.Pt ponto = destino; ponto != null; ponto = anteriores.get(ponto)) {
            caminho.addFirst(ponto);
            if (ponto.equals(origem)) break;
        }
        return caminho;
    }
}
