import java.util.*;
import org.w3c.dom.*;

/** Converte somente a malha viária do OpenStreetMap em ruas navegáveis. */
public final class MapDataController {
    private static final Set<String> TIPOS_DE_RUA = Set.of(
            "motorway", "motorway_link", "trunk", "trunk_link",
            "primary", "primary_link", "secondary", "secondary_link",
            "tertiary", "tertiary_link", "unclassified", "residential",
            "living_street", "service", "road", "pedestrian");

    private MapDataController() {}

    public static void carregar(LinhaPropria jogo, Document documento, LinhaPropria.Estado alvo) {
        NodeList vias = documento.getElementsByTagName("way");
        for (int k = 0; k < vias.getLength(); k++) {
            Element via = (Element) vias.item(k);
            NodeList tags = via.getElementsByTagName("tag");
            String tipoRua = null;
            for (int n = 0; n < tags.getLength(); n++) {
                Element tag = (Element) tags.item(n);
                if ("highway".equals(tag.getAttribute("k"))) {
                    tipoRua = tag.getAttribute("v");
                    break;
                }
            }
            // Edifícios, pontos de interesse e caminhos de pedestres não entram no mapa.
            if (tipoRua == null || !TIPOS_DE_RUA.contains(tipoRua)) continue;

            long id = Long.parseLong(via.getAttribute("id"));
            if (alvo.vias.contains(id)) continue;

            NodeList nos = via.getElementsByTagName("nd");
            if (nos.getLength() < 2) continue;
            LinhaPropria.Pt[] pontos = new LinhaPropria.Pt[nos.getLength()];
            for (int n = 0; n < pontos.length; n++) {
                Element no = (Element) nos.item(n);
                pontos[n] = new LinhaPropria.Pt(
                        (Double.parseDouble(no.getAttribute("lon")) - jogo.s.lon)
                                * 111320 * Math.cos(Math.toRadians(jogo.s.lat)),
                        (Double.parseDouble(no.getAttribute("lat")) - jogo.s.lat) * 111320);
            }

            // Preserva vias longas que cruzam o lote mesmo sem nós dentro dele.
            if (jogo.filtro != null && !tocaBloco(pontos, jogo.filtro)) continue;

            alvo.vias.add(id);
            alvo.ruas.add(pontos);
            if (alvo == jogo.s && permiteOnibus(tipoRua)) {
                if (alvo.viasOnibus == null) alvo.viasOnibus = new ArrayList<>();
                alvo.viasOnibus.add(pontos);
                ligar(jogo, pontos);
            }
        }
    }

    private static boolean tocaBloco(LinhaPropria.Pt[] pontos, LinhaPropria.Bloco bloco) {
        double minX = bloco.i() * LinhaPropria.T, maxX = minX + LinhaPropria.T;
        double minY = bloco.j() * LinhaPropria.T, maxY = minY + LinhaPropria.T;
        for (LinhaPropria.Pt p : pontos)
            if (p.x() >= minX && p.x() <= maxX && p.y() >= minY && p.y() <= maxY) return true;
        for (int i = 1; i < pontos.length; i++) {
            double x0 = pontos[i - 1].x(), y0 = pontos[i - 1].y();
            double dx = pontos[i].x() - x0, dy = pontos[i].y() - y0;
            double[] intervalo = {0.0, 1.0};
            if (cortar(-dx, x0 - minX, intervalo) && cortar(dx, maxX - x0, intervalo)
                    && cortar(-dy, y0 - minY, intervalo) && cortar(dy, maxY - y0, intervalo))
                return true;
        }
        return false;
    }

    private static boolean cortar(double p, double q, double[] intervalo) {
        if (p == 0) return q >= 0;
        double r = q / p;
        if (p < 0) {
            if (r > intervalo[1]) return false;
            if (r > intervalo[0]) intervalo[0] = r;
        } else {
            if (r < intervalo[0]) return false;
            if (r < intervalo[1]) intervalo[1] = r;
        }
        return true;
    }

    private static boolean permiteOnibus(String via) {
        return Set.of("motorway", "motorway_link", "trunk", "trunk_link",
                "primary", "primary_link", "secondary", "secondary_link",
                "tertiary", "tertiary_link", "unclassified", "residential",
                "living_street", "service", "road").contains(via);
    }

    public static void ligar(LinhaPropria jogo, LinhaPropria.Pt[] rua) {
        for (int i = 1; i < rua.length; i++) {
            jogo.grafo.computeIfAbsent(rua[i - 1], k -> new ArrayList<>()).add(rua[i]);
            jogo.grafo.computeIfAbsent(rua[i], k -> new ArrayList<>()).add(rua[i - 1]);
        }
    }
}
