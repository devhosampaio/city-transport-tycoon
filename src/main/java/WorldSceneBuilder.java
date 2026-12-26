import java.util.*;

/**
 * Monta e mantém em cache a lista ordenada de elementos do cenário.
 * A classe prepara os dados espaciais; WorldRenderer continua responsável pelo desenho.
 */
public final class WorldSceneBuilder {
    public record Cena(double fundo, LinhaPropria.Predio predio,
            LinhaPropria.Pt arvore, boolean detalhe) {}

    private List<Cena> cache;
    private int quantidadeVias = -1;

    public void invalidar(){cache=null;quantidadeVias=-1;}

    public List<Cena> construir(LinhaPropria jogo) {
        int totalVias = jogo.s.vias.size() + jogo.previa.vias.size();
        if (cache != null && quantidadeVias == totalVias) return cache;

        quantidadeVias = totalVias;
        cache = new ArrayList<>();
        Set<LinhaPropria.Bloco> ocupado = new HashSet<>();

        for (LinhaPropria.Pt[] rua : juntar(jogo.s.ruas, jogo.previa.ruas)) {
            for (int i = 1; i < rua.length; i++) {
                double comprimento = rua[i - 1].dist(rua[i]);
                for (double d = 0; d <= comprimento; d += 8) {
                    LinhaPropria.Pt ponto = SimulationEngine.em(
                            List.of(rua[i - 1], rua[i]), d);
                    marcar(ocupado, ponto);
                }
            }
        }

        Set<LinhaPropria.Predio> proprios = new HashSet<>(jogo.s.predios);
        for (LinhaPropria.Predio predio : juntar(jogo.s.predios, jogo.previa.predios)) {
            for (LinhaPropria.Pt ponto : predio.base()) marcar(ocupado, ponto);
            LinhaPropria.Pt origem = predio.base()[0];
            cache.add(new Cena(origem.x() + origem.y(), predio, null,
                    proprios.contains(predio)));
        }

        Set<LinhaPropria.Bloco> blocosComMapa = new HashSet<>(jogo.s.blocos);
        blocosComMapa.addAll(jogo.baixados.keySet());
        for (LinhaPropria.Bloco bloco : blocosComMapa) {
            Random aleatorio = new Random(bloco.i() * 7919L + bloco.j());
            for (int n = 0; n < 500; n++) {
                LinhaPropria.Pt ponto = new LinhaPropria.Pt(
                        (bloco.i() + aleatorio.nextDouble()) * LinhaPropria.T,
                        (bloco.j() + aleatorio.nextDouble()) * LinhaPropria.T);
                LinhaPropria.Bloco celula = new LinhaPropria.Bloco(
                        (int) Math.floor(ponto.x() / 20),
                        (int) Math.floor(ponto.y() / 20));
                if (!ocupado.contains(celula)) {
                    cache.add(new Cena(ponto.x() + ponto.y(), null, ponto, false));
                }
            }
        }

        cache.sort((a, b) -> Double.compare(b.fundo(), a.fundo()));
        return cache;
    }

    private static <E> List<E> juntar(List<E> a, List<E> b) {
        List<E> resultado = new ArrayList<>(a);
        resultado.addAll(b);
        return resultado;
    }

    private static void marcar(Set<LinhaPropria.Bloco> celulas, LinhaPropria.Pt ponto) {
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                celulas.add(new LinhaPropria.Bloco(
                        (int) Math.floor(ponto.x() / 20) + i,
                        (int) Math.floor(ponto.y() / 20) + j));
            }
        }
    }
}
