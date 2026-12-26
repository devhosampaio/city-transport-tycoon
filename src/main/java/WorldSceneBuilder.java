import java.util.*;

/**
 * Monta e mantém em cache a lista ordenada de elementos do cenário.
 * A classe prepara os dados espaciais; WorldRenderer continua responsável pelo desenho.
 */
public final class WorldSceneBuilder {
    public record Cena(double fundo, LinhaPropria.Predio predio,
            LinhaPropria.Pt arvore, boolean detalhe) {}

    private List<Cena> cache;
    private int assinatura = Integer.MIN_VALUE;

    public void invalidar(){cache=null;assinatura=Integer.MIN_VALUE;}

    public List<Cena> construir(LinhaPropria jogo) {
        int novaAssinatura = Objects.hash(jogo.s.vias.size(), jogo.previa.vias.size(),
                jogo.s.blocos.size(), jogo.s.predios.size(), jogo.previa.predios.size());
        if (cache != null && assinatura == novaAssinatura) return cache;

        assinatura = novaAssinatura;
        cache = new ArrayList<>();
        Set<LinhaPropria.Bloco> ocupado = new HashSet<>();

        for (LinhaPropria.Pt[] rua : juntar(jogo.s.ruas, jogo.previa.ruas)) {
            for (int i = 1; i < rua.length; i++) {
                double comprimento = rua[i - 1].dist(rua[i]);
                for (double d = 0; d <= comprimento; d += 5) {
                    LinhaPropria.Pt ponto = SimulationEngine.em(
                            List.of(rua[i - 1], rua[i]), d);
                    marcarCorredorViario(ocupado, ponto, 28);
                }
            }
        }

        Set<LinhaPropria.Predio> proprios = new HashSet<>(jogo.s.predios);
        for (LinhaPropria.Predio predio : juntar(jogo.s.predios, jogo.previa.predios)) {
            marcarBase(ocupado, predio.base());
            LinhaPropria.Pt origem = predio.base()[0];
            cache.add(new Cena(origem.x() + origem.y(), predio, null,
                    proprios.contains(predio)));
        }

        // Preenche áreas livres dos lotes comprados com construções fictícias,
        // sem deslocar nem alterar a malha viária real do OpenStreetMap.
        for (LinhaPropria.Bloco bloco : jogo.s.blocos) {
            Random edificios = new Random(bloco.i() * 104729L + bloco.j() * 13007L);
            for (int n = 0; n < 180; n++) {
                double x = (bloco.i() + 0.04 + edificios.nextDouble() * 0.92) * LinhaPropria.T;
                double y = (bloco.j() + 0.04 + edificios.nextDouble() * 0.92) * LinhaPropria.T;
                double largura = 28 + edificios.nextDouble() * 38;
                double profundidade = 24 + edificios.nextDouble() * 34;
                LinhaPropria.Pt[] base = {
                    new LinhaPropria.Pt(x-largura/2,y-profundidade/2),
                    new LinhaPropria.Pt(x+largura/2,y-profundidade/2),
                    new LinhaPropria.Pt(x+largura/2,y+profundidade/2),
                    new LinhaPropria.Pt(x-largura/2,y+profundidade/2)
                };
                if (!livre(ocupado, base)) continue;
                String tipo = tipoFicticio(edificios.nextDouble());
                double altura = tipo.equals("hospital") || tipo.equals("universidade")
                        || tipo.equals("shopping") ? 18 + edificios.nextDouble()*18
                        : 7 + edificios.nextDouble()*16;
                LinhaPropria.Predio predio = new LinhaPropria.Predio(base, altura, tipo, "");
                marcarBase(ocupado, base);
                cache.add(new Cena(x+y, predio, null, false));
            }
        }

        Set<LinhaPropria.Bloco> blocosComMapa = new HashSet<>(jogo.s.blocos);
        blocosComMapa.addAll(jogo.baixados.keySet());
        for (LinhaPropria.Bloco bloco : blocosComMapa) {
            Random aleatorio = new Random(bloco.i() * 7919L + bloco.j());
            for (int n = 0; n < 260; n++) {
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

    private static String tipoFicticio(double sorte) {
        if (sorte < 0.025) return "aeroporto";
        if (sorte < 0.075) return "hospital";
        if (sorte < 0.13) return "universidade";
        if (sorte < 0.22) return "escola";
        if (sorte < 0.34) return "shopping";
        if (sorte < 0.43) return "farmacia";
        if (sorte < 0.52) return "mercado";
        return "residencial";
    }

    private static boolean livre(Set<LinhaPropria.Bloco> ocupado, LinhaPropria.Pt[] base) {
        double minX=Double.POSITIVE_INFINITY,minY=Double.POSITIVE_INFINITY;
        double maxX=Double.NEGATIVE_INFINITY,maxY=Double.NEGATIVE_INFINITY;
        for(LinhaPropria.Pt p:base){minX=Math.min(minX,p.x());maxX=Math.max(maxX,p.x());minY=Math.min(minY,p.y());maxY=Math.max(maxY,p.y());}
        for(double x=minX-8;x<=maxX+8;x+=20)
            for(double y=minY-8;y<=maxY+8;y+=20)
                if(ocupado.contains(new LinhaPropria.Bloco((int)Math.floor(x/20),(int)Math.floor(y/20))))return false;
        return true;
    }


    /** Reserva a faixa completa da rua e das calçadas para não gerar prédios sobre elas. */
    private static void marcarCorredorViario(Set<LinhaPropria.Bloco> celulas,
            LinhaPropria.Pt ponto, double raio) {
        for (double x = -raio; x <= raio; x += 20) {
            for (double y = -raio; y <= raio; y += 20) {
                if (x*x + y*y <= raio*raio) {
                    celulas.add(new LinhaPropria.Bloco(
                            (int)Math.floor((ponto.x()+x)/20),
                            (int)Math.floor((ponto.y()+y)/20)));
                }
            }
        }
    }

    private static void marcarBase(Set<LinhaPropria.Bloco> celulas,LinhaPropria.Pt[] base) {
        double minX=Double.POSITIVE_INFINITY,minY=Double.POSITIVE_INFINITY;
        double maxX=Double.NEGATIVE_INFINITY,maxY=Double.NEGATIVE_INFINITY;
        for(LinhaPropria.Pt p:base){minX=Math.min(minX,p.x());maxX=Math.max(maxX,p.x());minY=Math.min(minY,p.y());maxY=Math.max(maxY,p.y());}
        for(double x=minX-8;x<=maxX+8;x+=20)
            for(double y=minY-8;y<=maxY+8;y+=20)
                celulas.add(new LinhaPropria.Bloco((int)Math.floor(x/20),(int)Math.floor(y/20)));
    }

    private static void marcar(Set<LinhaPropria.Bloco> celulas, LinhaPropria.Pt ponto) {
        celulas.add(new LinhaPropria.Bloco(
                (int) Math.floor(ponto.x() / 20),
                (int) Math.floor(ponto.y() / 20)));
    }
}
