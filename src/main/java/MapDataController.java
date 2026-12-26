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

            String tipo = classificar(atributos);
            boolean pontoInteresse = atributos.containsKey("amenity")
                    || atributos.containsKey("shop") || atributos.containsKey("aeroway")
                    || atributos.containsKey("leisure");
            boolean estrutura = atributos.containsKey("building") || pontoInteresse;
            if (estrutura && pontos.length >= 3) {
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
                LinhaPropria.Pt[] baseReduzida = reduzirBase(pontos, 0.48);
                alvo.predios.add(new LinhaPropria.Predio(baseReduzida, altura, tipo,
                        atributos.getOrDefault("name", "")));
            } else if (atributos.containsKey("highway")) {
                alvo.ruas.add(pontos);
                if (alvo == jogo.s && permiteOnibus(atributos.get("highway"))) {
                    if (alvo.viasOnibus == null) alvo.viasOnibus = new ArrayList<>();
                    alvo.viasOnibus.add(pontos);
                    ligar(jogo, pontos);
                }
            }
        }
    }

    private static boolean permiteOnibus(String via) {
        return Set.of("motorway", "motorway_link", "trunk", "trunk_link",
                "primary", "primary_link", "secondary", "secondary_link",
                "tertiary", "tertiary_link", "unclassified", "residential",
                "living_street", "service", "road").contains(via);
    }

    private static String classificar(Map<String, String> tags) {
        String amenity = tags.getOrDefault("amenity", "");
        String shop = tags.getOrDefault("shop", "");
        String aeroway = tags.getOrDefault("aeroway", "");
        String leisure = tags.getOrDefault("leisure", "");
        if (amenity.equals("hospital") || amenity.equals("clinic")) return "hospital";
        if (amenity.equals("university") || amenity.equals("college")) return "universidade";
        if (amenity.equals("school") || amenity.equals("kindergarten")) return "escola";
        if (amenity.equals("pharmacy") || shop.equals("chemist")) return "farmacia";
        if (shop.equals("mall") || amenity.equals("marketplace")) return "shopping";
        if (aeroway.equals("terminal") || aeroway.equals("hangar")
                || aeroway.equals("aerodrome")) return "aeroporto";
        if (amenity.equals("fire_station") || amenity.equals("police")) return "servico";
        if (amenity.equals("bank")) return "banco";
        if (amenity.equals("supermarket") || shop.equals("supermarket")) return "mercado";
        if (leisure.equals("sports_centre") || leisure.equals("stadium")) return "esporte";
        if (tags.containsKey("building")) return "residencial";
        return "comercial";
    }

    // Reduz a implantação em torno do centro para criar recuo entre fachada e calçada.
    private static LinhaPropria.Pt[] reduzirBase(LinhaPropria.Pt[] pontos, double escala) {
        double cx = 0, cy = 0;
        for (LinhaPropria.Pt p : pontos) { cx += p.x(); cy += p.y(); }
        cx /= pontos.length; cy /= pontos.length;
        LinhaPropria.Pt[] reduzida = new LinhaPropria.Pt[pontos.length];
        for (int i = 0; i < pontos.length; i++)
            reduzida[i] = new LinhaPropria.Pt(cx + (pontos[i].x() - cx) * escala,
                    cy + (pontos[i].y() - cy) * escala);
        return reduzida;
    }

    public static void ligar(LinhaPropria jogo, LinhaPropria.Pt[] rua) {
        for (int i = 1; i < rua.length; i++) {
            jogo.grafo.computeIfAbsent(rua[i - 1], k -> new ArrayList<>()).add(rua[i]);
            jogo.grafo.computeIfAbsent(rua[i], k -> new ArrayList<>()).add(rua[i - 1]);
        }
    }
}
