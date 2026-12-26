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
            .connectTimeout(Duration.ofSeconds(25)).build();

    private MapService() {}

    public record Cidade(String nome, String estado, double latitude, double longitude,
            double sul, double norte, double oeste, double leste, long areaId) {}

    private static byte[] pedir(String url, String corpo) throws Exception {
        HttpRequest.Builder requisicao = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(100))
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

        progresso.accept("Baixando o mapa em áreas menores para evitar sobrecarga dos servidores...");
        try {
            Document dividido = baixarPorAreas(cidade, chave, progresso);
            java.nio.file.Files.write(arquivo.toPath(), serializar(dividido));
            progresso.accept("Mapa baixado. Preparando o mundo do jogo...");
            return dividido;
        } catch (Exception erro) {
            throw new IOException("Não foi possível baixar o mapa completo: "
                    + erro.getMessage(), erro);
        }
    }

    private static Document baixarPorAreas(Cidade cidade, String chave,
            Consumer<String> progresso) throws Exception {
        Document combinado = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
        Element raiz = combinado.createElement("osm");
        combinado.appendChild(raiz);
        Set<String> ids = new HashSet<>();
        double passo = 0.0125;
        int total = (int)Math.ceil((cidade.norte()-cidade.sul())/passo)
                * (int)Math.ceil((cidade.leste()-cidade.oeste())/passo);
        int[] concluidas = {0};
        int[] subdivisoes = {0};

        for (double sul = cidade.sul(); sul < cidade.norte(); sul += passo) {
            for (double oeste = cidade.oeste(); oeste < cidade.leste(); oeste += passo) {
                double norte = Math.min(cidade.norte(), sul + passo);
                double leste = Math.min(cidade.leste(), oeste + passo);
                baixarAreaRecursiva(cidade, chave, sul, oeste, norte, leste, 0,
                        combinado, raiz, ids, concluidas, subdivisoes, total, progresso);
            }
        }
        if (ids.isEmpty()) throw new IOException("Nenhuma rua foi encontrada na cidade.");
        return combinado;
    }

    private static void baixarAreaRecursiva(Cidade cidade, String chave,
            double sul, double oeste, double norte, double leste, int nivel,
            Document combinado, Element raiz, Set<String> ids,
            int[] concluidas, int[] subdivisoes, int total, Consumer<String> progresso)
            throws Exception {
        String coordenadas = String.format(Locale.US, "%.7f_%.7f_%.7f_%.7f",
                sul, oeste, norte, leste);
        String hash = Integer.toHexString(coordenadas.hashCode());
        File arquivo = new File(CACHE, chave + "-area-" + hash + ".xml");
        Document parte = null;

        if (arquivo.isFile() && arquivo.length() > 0) {
            try {
                parte = ler(java.nio.file.Files.readAllBytes(arquivo.toPath()));
                if (parte.getElementsByTagName("remark").getLength() > 0) parte = null;
            } catch (Exception ignorado) { parte = null; }
        }

        if (parte == null) {
            String area = "";
            String caixa = String.format(Locale.US, "(%.7f,%.7f,%.7f,%.7f)",
                    sul, oeste, norte, leste);
            String consulta = "[out:xml][timeout:90];way" + area
                    + "[highway~\"^(motorway|motorway_link|trunk|trunk_link|primary|primary_link|secondary|secondary_link|tertiary|tertiary_link|unclassified|residential|living_street|service|road|pedestrian)$\"]"
                    + caixa + ";out geom;";
            String corpo = "data=" + URLEncoder.encode(consulta, StandardCharsets.UTF_8);
            Exception falha = null;
            String[] servidores = {
                "https://overpass.nchc.org.tw/api/interpreter",
                "https://overpass.private.coffee/api/interpreter",
                "https://overpass.kumi.systems/api/interpreter",
                "https://overpass-api.de/api/interpreter"
            };
            for (String servidor : servidores) {
                try {
                    parte = ler(pedir(servidor, corpo));
                    if (parte.getElementsByTagName("remark").getLength() > 0)
                        throw new IOException(parte.getElementsByTagName("remark").item(0)
                                .getTextContent().trim());
                    java.nio.file.Files.write(arquivo.toPath(), serializar(parte));
                    falha = null;
                    break;
                } catch (Exception erro) {
                    falha = erro;
                    parte = null;
                }
            }

            if (parte == null) {
                // Uma falha ao estabelecer conexão não é causada pelo tamanho da área.
                // Subdividir nesse caso multiplica requisições inúteis e piora o bloqueio.
                if (falhaDeConexao(falha)) {
                    throw new IOException("Não foi possível estabelecer conexão com os servidores "
                            + "do OpenStreetMap/Overpass. Verifique a conexão com a internet e tente "
                            + "novamente. Detalhe: " + falha.getMessage(), falha);
                }
                if (nivel >= 5 || (norte - sul) < 0.0005 || (leste - oeste) < 0.0005) {
                    throw new IOException("Falha ao baixar uma pequena área do mapa: "
                            + (falha == null ? "erro desconhecido" : falha.getMessage()), falha);
                }
                subdivisoes[0]++;
                double meioLat = (sul + norte) / 2.0;
                double meioLon = (oeste + leste) / 2.0;
                baixarAreaRecursiva(cidade, chave, sul, oeste, meioLat, meioLon, nivel + 1,
                        combinado, raiz, ids, concluidas, subdivisoes, total, progresso);
                baixarAreaRecursiva(cidade, chave, sul, meioLon, meioLat, leste, nivel + 1,
                        combinado, raiz, ids, concluidas, subdivisoes, total, progresso);
                baixarAreaRecursiva(cidade, chave, meioLat, oeste, norte, meioLon, nivel + 1,
                        combinado, raiz, ids, concluidas, subdivisoes, total, progresso);
                baixarAreaRecursiva(cidade, chave, meioLat, meioLon, norte, leste, nivel + 1,
                        combinado, raiz, ids, concluidas, subdivisoes, total, progresso);
                return;
            }
        }

        NodeList vias = parte.getElementsByTagName("way");
        for (int i = 0; i < vias.getLength(); i++) {
            Element via = (Element)vias.item(i);
            if (ids.add(via.getAttribute("id")))
                raiz.appendChild(combinado.importNode(via, true));
        }
        concluidas[0]++;
        progresso.accept("Mapa da cidade: " + concluidas[0] + " áreas concluídas"
                + (subdivisoes[0] > 0 ? " (" + subdivisoes[0] + " subdivisões extras)" : "")
                + "...");
    }

    private static boolean falhaDeConexao(Throwable erro) {
        for (Throwable atual = erro; atual != null; atual = atual.getCause()) {
            if (atual instanceof HttpConnectTimeoutException
                    || atual instanceof ConnectException
                    || atual instanceof UnknownHostException
                    || atual instanceof NoRouteToHostException) {
                return true;
            }
            String mensagem = atual.getMessage();
            if (mensagem != null) {
                String texto = mensagem.toLowerCase(Locale.ROOT);
                if (texto.contains("connect timed out")
                        || texto.contains("connection timed out")
                        || texto.contains("network is unreachable")
                        || texto.contains("no route to host")
                        || texto.contains("unknown host")) {
                    return true;
                }
            }
        }
        return false;
    }

    private static byte[] serializar(Document documento) throws Exception {
        java.io.ByteArrayOutputStream saida = new java.io.ByteArrayOutputStream();
        javax.xml.transform.Transformer transformer =
                javax.xml.transform.TransformerFactory.newInstance().newTransformer();
        transformer.transform(new javax.xml.transform.dom.DOMSource(documento),
                new javax.xml.transform.stream.StreamResult(saida));
        return saida.toByteArray();
    }

    private static Document validarMapa(Document documento) throws IOException {
        NodeList avisos = documento.getElementsByTagName("remark");
        if (avisos.getLength() > 0) {
            throw new IOException("Overpass recusou a consulta: "
                    + avisos.item(0).getTextContent().trim());
        }
        NodeList vias = documento.getElementsByTagName("way");
        boolean encontrouRua = false;
        for (int i = 0; i < vias.getLength() && !encontrouRua; i++) {
            NodeList tags = ((Element) vias.item(i)).getElementsByTagName("tag");
            for (int j = 0; j < tags.getLength(); j++) {
                Element tag = (Element) tags.item(j);
                if ("highway".equals(tag.getAttribute("k"))) {
                    encontrouRua = true;
                    break;
                }
            }
        }
        if (!encontrouRua) throw new IOException("O servidor não retornou ruas para esta área.");
        return documento;
    }

    /** Baixa um lote e só aceita respostas OSM completas e utilizáveis. */
    public static Document baixarMapa(String caixa) throws Exception {
        String consulta = "[out:xml][timeout:90];way"
                + "[highway~\"^(motorway|motorway_link|trunk|trunk_link|primary|primary_link|secondary|secondary_link|tertiary|tertiary_link|unclassified|residential|living_street|service|road|pedestrian)$\"]"
                + caixa + ";out geom;";
        String corpo = "data=" + URLEncoder.encode(consulta, StandardCharsets.UTF_8);
        Exception ultimoErro = null;
        for (String servidor : new String[]{
                "https://overpass.nchc.org.tw/api/interpreter",
                "https://overpass.private.coffee/api/interpreter",
                "https://overpass.kumi.systems/api/interpreter",
                "https://overpass-api.de/api/interpreter"}) {
            try {
                byte[] dados = pedir(servidor, corpo);
                Document documento = validarMapa(ler(dados));
                CACHE.mkdirs();
                File arquivo = new File(CACHE, caixa.replaceAll("[()]", "").replace(',', '_') + ".xml");
                java.nio.file.Files.write(arquivo.toPath(), dados);
                return documento;
            } catch (Exception erro) { ultimoErro = erro; }
        }
        throw ultimoErro;
    }
}
