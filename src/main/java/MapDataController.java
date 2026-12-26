import java.util.*;
import org.w3c.dom.*;

/** Converte dados do OpenStreetMap em ruas, prédios e conexões navegáveis. */
public final class MapDataController {
    private MapDataController() {}

    public static void carregar(LinhaPropria jogo, Document documento, LinhaPropria.Estado alvo) {
        NodeList vias = documento.getElementsByTagName("way");
        for (int k = 0; k < vias.getLength(); k++) {
            Element via = (Element) vias.item(k);
            long id = Long.parseLong(via.getAttribute("id"));
            if (alvo.vias.contains(id)) continue;

            NodeList nos = via.getElementsByTagName("nd");
            NodeList tags = via.getElementsByTagName("tag");
            LinhaPropria.Pt[] pontos = new LinhaPropria.Pt[nos.getLength()];
            for (int n = 0; n < pontos.length; n++) {
                Element no = (Element) nos.item(n);
                pontos[n] = new LinhaPropria.Pt(
                        (Double.parseDouble(no.getAttribute("lon")) - jogo.s.lon)
                                * 111320 * Math.cos(Math.toRadians(jogo.s.lat)),
                        (Double.parseDouble(no.getAttribute("lat")) - jogo.s.lat) * 111320);
            }

            if (jogo.filtro != null
                    && Arrays.stream(pontos).noneMatch(p -> LinhaPropria.bloco(p).equals(jogo.filtro))) {
                continue;
            }

            alvo.vias.add(id);
            Map<String, String> atributos = new HashMap<>();
            for (int n = 0; n < tags.getLength(); n++) {
                Element tag = (Element) tags.item(n);
                atributos.put(tag.getAttribute("k"), tag.getAttribute("v"));
            }

            if (atributos.containsKey("building")) {
                double altura = 6;
                try {
                    if (atributos.containsKey("height")) {
                        altura = Double.parseDouble(atributos.get("height"));
                    } else if (atributos.containsKey("building:levels")) {
                        altura = 3 * Double.parseDouble(atributos.get("building:levels"));
                    }
                } catch (NumberFormatException ignorado) {
                    // Mantém a altura padrão quando o dado do mapa é inválido.
                }
                alvo.predios.add(new LinhaPropria.Predio(pontos, altura));
            } else {
                alvo.ruas.add(pontos);
                if (alvo == jogo.s) ligar(jogo, pontos);
            }
        }
    }

    public static void ligar(LinhaPropria jogo, LinhaPropria.Pt[] rua) {
        for (int i = 1; i < rua.length; i++) {
            jogo.grafo.computeIfAbsent(rua[i - 1], k -> new ArrayList<>()).add(rua[i]);
            jogo.grafo.computeIfAbsent(rua[i], k -> new ArrayList<>()).add(rua[i - 1]);
        }
    }
}
