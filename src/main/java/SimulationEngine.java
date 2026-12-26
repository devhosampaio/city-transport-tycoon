import java.util.List;

/**
 * Executa a simulação econômica e operacional do transporte.
 * Não desenha a cena nem controla a interface; recebe o estado atual
 * e aplica nele a passagem do tempo.
 */
public final class SimulationEngine {
    private SimulationEngine() {}

    public static void atualizar(LinhaPropria.Estado estado, double dt) {
        if (estado == null || dt <= 0) return;

        for (LinhaPropria.Parada parada : estado.paradas) {
            boolean atendida = estado.linhas.stream()
                    .anyMatch(linha -> linha.paradas.contains(parada));
            if (!atendida) continue;

            long edificiosProximos = estado.predios.stream()
                    .filter(predio -> predio.base()[0].dist(parada.p) < 300)
                    .count();
            parada.fila = Math.min(60,
                    parada.fila + (0.5 + Math.min(edificiosProximos, 300) / 200.0) * dt);
        }

        for (LinhaPropria.Linha linha : estado.linhas) {
            if (linha.rota == null || linha.rota.size() < 2) continue;
            double total = comprimento(linha.rota);

            for (LinhaPropria.Onibus onibus : linha.onibus) {
                if (onibus.espera > 0) {
                    onibus.espera = Math.max(0, onibus.espera - dt);
                } else {
                    onibus.d = Math.max(0, Math.min(total,
                            onibus.d + 60 * dt * onibus.sentido));
                    estado.dinheiro -= 60 * dt * 0.003;

                    LinhaPropria.Pt posicao = em(linha.rota, onibus.d);
                    for (LinhaPropria.Parada parada : linha.paradas) {
                        if (parada != onibus.ultima && posicao.dist(parada.p) < 20) {
                            int descem = (int) Math.ceil(onibus.carga * 0.35);
                            int sobem = Math.min((int) parada.fila,
                                    40 - onibus.carga + descem);
                            onibus.carga += sobem - descem;
                            parada.fila -= sobem;
                            estado.entregues += descem;
                            estado.dinheiro += descem * 27;
                            onibus.ultima = parada;
                            if (sobem + descem > 0) {
                                onibus.espera = Math.min(6, 1 + (sobem + descem) * 0.15);
                            }
                            break;
                        }
                    }

                    if (onibus.d >= total) onibus.sentido = -1;
                    if (onibus.d <= 0) onibus.sentido = 1;
                }

                LinhaPropria.Pt anterior = em(linha.rota,
                        onibus.d - 14 * onibus.sentido);
                LinhaPropria.Pt seguinte = em(linha.rota,
                        onibus.d + 14 * onibus.sentido);
                double rumoAlvo = Math.atan2(
                        seguinte.y() - anterior.y(),
                        seguinte.x() - anterior.x());
                onibus.rumo += Math.atan2(
                        Math.sin(rumoAlvo - onibus.rumo),
                        Math.cos(rumoAlvo - onibus.rumo)) * Math.min(1, 7 * dt);
            }
        }
    }

    public static double comprimento(List<LinhaPropria.Pt> rota) {
        if (rota == null || rota.size() < 2) return 0;
        double total = 0;
        for (int i = 1; i < rota.size(); i++) {
            total += rota.get(i - 1).dist(rota.get(i));
        }
        return total;
    }

    public static LinhaPropria.Pt em(List<LinhaPropria.Pt> rota, double distancia) {
        if (rota == null || rota.isEmpty()) return new LinhaPropria.Pt(0, 0);

        double restante = Math.max(0, distancia);
        for (int i = 1; i < rota.size(); i++) {
            LinhaPropria.Pt inicio = rota.get(i - 1);
            LinhaPropria.Pt fim = rota.get(i);
            double trecho = inicio.dist(fim);

            if (restante <= trecho && trecho > 0) {
                double proporcao = restante / trecho;
                return new LinhaPropria.Pt(
                        inicio.x() + (fim.x() - inicio.x()) * proporcao,
                        inicio.y() + (fim.y() - inicio.y()) * proporcao);
            }
            restante -= trecho;
        }
        return rota.get(rota.size() - 1);
    }
}
