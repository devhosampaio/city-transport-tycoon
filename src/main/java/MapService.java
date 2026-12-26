import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.function.Consumer;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;

/** Integração com Nominatim e Overpass para baixar o mapa completo de uma cidade. */
public final class MapService {
    private static final File CACHE = new File(System.getProperty("user.home"), ".linhapropria-mapas");
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(20)).build();

    private MapService() {}

    public record Cidade(String nome, String estado, double latitude, double longitude,
            double sul, double norte, double oeste, double leste, long areaId) {}

    private static byte[] pedir(String url, String corpo) throws Exception {
        HttpRequest.Builder requisicao = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(180))
                .header("User-Agent", "LinhaPropria/0.4 (city map preloader)");
        if (corpo != null) {
            requisicao.header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(corpo));
        }
        HttpResponse<byte[]> resposta = HTTP.send(requisicao.build(),
                HttpResponse.BodyHandlers.ofByteArray());
        if (resposta.statusCode() != 200)
            throw new IOException("servidor respondeu HTTP " + resposta.statusCode());
        return resposta.body();
    }

    private static Document ler(byte[] dados) throws Exception {
        DocumentBuilderFactory fabrica = DocumentBuilderFactory.newInstance();
        fabrica.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        return fabrica.newDocumentBuilder().parse(new ByteArrayInputStream(dados));
    }

    public static Cidade buscarCidade(String nome, String estado) throws Exception {
        String busca = nome.trim() + ", " + estado.trim() + ", Brasil";
        String url = "https://nominatim.openstreetmap.org/search?format=xml&addressdetails=1"
                + "&limit=10&polygon_geojson=0&q="
                + URLEncoder.encode(busca, StandardCharsets.UTF_8);
        Document documento = ler(pedir(url, null));
        NodeList lugares = documento.getElementsByTagName("place");
        Element escolhido = null;
        for (int i = 0; i < lugares.getLength(); i++) {
            Element lugar = (Element) lugares.item(i);
            if ("relation".equals(lugar.getAttribute("osm_type"))) {
                escolhido = lugar;
                break;
            }
            if (escolhido == null) escolhido = lugar;
        }
        if (escolhido == null) throw new IOException("Cidade não encontrada no OpenStreetMap.");

        String[] caixa = escolhido.getAttribute("boundingbox").split(",");
        if (caixa.length != 4) throw new IOException("O mapa não informou os limites da cidade.");
        double sul = Double.parseDouble(caixa[0]);
        double norte = Double.parseDouble(caixa[1]);
        double oeste = Double.parseDouble(caixa[2]);
        double leste = Double.parseDouble(caixa[3]);
        String tipo = escolhido.getAttribute("osm_type");
        long osmId = Long.parseLong(escolhido.getAttribute("osm_id"));
        long areaId = "relation".equals(tipo) ? 3_600_000_000L + osmId
                : "way".equals(tipo) ? 2_400_000_000L + osmId : 0L;
        return new Cidade(nome.trim(), estado.trim(),
                Double.parseDouble(escolhido.getAttribute("lat")),
                Double.parseDouble(escolhido.getAttribute("lon")),
                sul, norte, oeste, leste, areaId);
    }

    public static Document baixarCidade(Cidade cidade, Consumer<String> progresso) throws Exception {
        CACHE.mkdirs();
        String chave = (cidade.nome() + "-" + cidade.estado() + "-" + cidade.areaId())
                .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-");
        File arquivo = new File(CACHE, chave + "-cidade.xml");
        if (arquivo.isFile() && arquivo.length() > 0) {
            progresso.accept("Abrindo mapa completo salvo neste computador...");
            return ler(java.nio.file.Files.readAllBytes(arquivo.toPath()));
        }

        progresso.accept("Preparando o download das ruas e construções de " + cidade.nome() + "...");
        String area = cidade.areaId() > 0 ? "(area:" + cidade.areaId() + ")" : "";
        String caixa = String.format(Locale.US, "(%.7f,%.7f,%.7f,%.7f)",
                cidade.sul(), cidade.oeste(), cidade.norte(), cidade.leste());
        String consulta = "[out:xml][timeout:180];("
                + "way" + area + "[highway]" + caixa + ";"
                + "way" + area + "[building]" + caixa + ";"
                + "way" + area + "[amenity~\"^(hospital|clinic|university|college|school|kindergarten|pharmacy|marketplace|fire_station|police|bank|supermarket)$\"]" + caixa + ";"
                + "way" + area + "[shop]" + caixa + ";"
                + "way" + area + "[aeroway~\"^(terminal|hangar)$\"]" + caixa + ";"
                + "way" + area + "[leisure~\"^(sports_centre|stadium)$\"]" + caixa + ";);out geom;";
        String corpo = "data=" + URLEncoder.encode(consulta, StandardCharsets.UTF_8);
        Exception ultimoErro = null;
        String[] servidores = {
            "https://overpass-api.de/api/interpreter",
            "https://overpass.private.coffee/api/interpreter",
            "https://overpass.kumi.systems/api/interpreter"
        };
        for (int i = 0; i < servidores.length; i++) {
            try {
                progresso.accept("Baixando o mapa completo (" + (i + 1) + "/" + servidores.length + ")...");
                byte[] dados = pedir(servidores[i], corpo);
                Document documento = ler(dados);
                if (documento.getElementsByTagName("remark").getLength() > 0)
                    throw new IOException(documento.getElementsByTagName("remark").item(0)
                            .getTextContent().trim());
                if (documento.getElementsByTagName("way").getLength() == 0)
                    throw new IOException("O mapa retornou vazio. Confira o nome da cidade e do estado.");
                java.nio.file.Files.write(arquivo.toPath(), dados);
                progresso.accept("Mapa baixado. Preparando o mundo do jogo...");
                return documento;
            } catch (Exception erro) {
                ultimoErro = erro;
            }
        }

        // Se a consulta única exceder o limite do servidor, baixa a mesma área em
        // quadrantes menores. O resultado final continua sendo o mapa integral.
        progresso.accept("A cidade é extensa. Dividindo o download em áreas menores...");
        try {
            Document dividido = baixarPorAreas(cidade, chave, progresso);
            java.nio.file.Files.write(arquivo.toPath(), serializar(dividido));
            return dividido;
        } catch (Exception erro) {
            ultimoErro = erro;
        }
        throw new IOException("Não foi possível baixar o mapa completo: "
                + (ultimoErro == null ? "erro desconhecido" : ultimoErro.getMessage()), ultimoErro);
    }

    private static Document baixarPorAreas(Cidade cidade, String chave,
            Consumer<String> progresso) throws Exception {
        Document combinado = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
        Element raiz = combinado.createElement("osm");
        combinado.appendChild(raiz);
        Set<String> ids = new HashSet<>();
        double passo = 0.06;
        int total = (int)Math.ceil((cidade.norte()-cidade.sul())/passo)
                * (int)Math.ceil((cidade.leste()-cidade.oeste())/passo);
        int atual = 0;
        for (double sul = cidade.sul(); sul < cidade.norte(); sul += passo) {
            for (double oeste = cidade.oeste(); oeste < cidade.leste(); oeste += passo) {
                atual++;
                double norte = Math.min(cidade.norte(), sul + passo);
                double leste = Math.min(cidade.leste(), oeste + passo);
                String nomeBloco = chave + "-parte-" + atual + ".xml";
                File arquivo = new File(CACHE, nomeBloco);
                Document parte;
                if (arquivo.isFile() && arquivo.length() > 0) {
                    parte = ler(java.nio.file.Files.readAllBytes(arquivo.toPath()));
                } else {
                    String area = cidade.areaId() > 0 ? "(area:" + cidade.areaId() + ")" : "";
                    String caixa = String.format(Locale.US, "(%.7f,%.7f,%.7f,%.7f)",
                            sul, oeste, norte, leste);
                    String consulta = "[out:xml][timeout:90];(way" + area
                            + "[highway]" + caixa + ";way" + area + "[building]" + caixa
                            + ";way" + area + "[amenity~\"^(hospital|clinic|university|college|school|kindergarten|pharmacy|marketplace|fire_station|police|bank|supermarket)$\"]" + caixa + ";way" + area + "[shop]" + caixa
                            + ";way" + area + "[aeroway~\"^(terminal|hangar)$\"]" + caixa
                            + ";way" + area + "[leisure~\"^(sports_centre|stadium)$\"]" + caixa + ";);out geom;";
                    String corpo = "data=" + URLEncoder.encode(consulta, StandardCharsets.UTF_8);
                    Exception falha = null;
                    parte = null;
                    for (String servidor : new String[]{"https://overpass-api.de/api/interpreter",
                            "https://overpass.private.coffee/api/interpreter",
                            "https://overpass.kumi.systems/api/interpreter"}) {
                        try {
                            parte = ler(pedir(servidor, corpo));
                            if (parte.getElementsByTagName("remark").getLength() > 0)
                                throw new IOException(parte.getElementsByTagName("remark").item(0)
                                        .getTextContent().trim());
                            java.nio.file.Files.write(arquivo.toPath(), serializar(parte));
                            break;
                        } catch (Exception e) { falha = e; parte = null; }
                    }
                    if (parte == null) throw new IOException("Falha ao baixar uma área da cidade: "
                            + (falha == null ? "erro desconhecido" : falha.getMessage()), falha);
                }
                NodeList vias = parte.getElementsByTagName("way");
                for (int i = 0; i < vias.getLength(); i++) {
                    Element via = (Element)vias.item(i);
                    if (ids.add(via.getAttribute("id")))
                        raiz.appendChild(combinado.importNode(via, true));
                }
                progresso.accept("Mapa da cidade: área " + atual + " de " + total + " concluída...");
            }
        }
        if (ids.isEmpty()) throw new IOException("Nenhuma rua ou construção foi encontrada na cidade.");
        return combinado;
    }

    private static byte[] serializar(Document documento) throws Exception {
        java.io.ByteArrayOutputStream saida = new java.io.ByteArrayOutputStream();
        javax.xml.transform.Transformer transformer =
                javax.xml.transform.TransformerFactory.newInstance().newTransformer();
        transformer.transform(new javax.xml.transform.dom.DOMSource(documento),
                new javax.xml.transform.stream.StreamResult(saida));
        return saida.toByteArray();
    }

    /** Mantido para compatibilidade com o carregamento antigo por lote. */
    public static Document baixarMapa(String caixa) throws Exception {
        String consulta = "[out:xml][timeout:45];(way[highway]" + caixa
                + ";way[building]" + caixa + ";);out geom;";
        String corpo = "data=" + URLEncoder.encode(consulta, StandardCharsets.UTF_8);
        Exception ultimoErro = null;
        for (String servidor : new String[]{"https://overpass-api.de/api/interpreter",
                "https://overpass.private.coffee/api/interpreter"}) {
            try {
                byte[] dados = pedir(servidor, corpo);
                Document documento = ler(dados);
                CACHE.mkdirs();
                File arquivo = new File(CACHE, caixa.replaceAll("[()]", "").replace(',', '_') + ".xml");
                java.nio.file.Files.write(arquivo.toPath(), dados);
                return documento;
            } catch (Exception erro) { ultimoErro = erro; }
        }
        throw ultimoErro;
    }
}
