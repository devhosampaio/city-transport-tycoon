import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

/** Integração externa com OpenStreetMap, Overpass e Nominatim. */
public final class MapService {
    private static final File CACHE = new File(System.getProperty("user.home"), ".linhapropria-mapas");
    private MapService() {}

    public record Coordenadas(double latitude, double longitude) {}

    private static byte[] pedir(String url, String corpo) throws Exception {
        HttpRequest.Builder requisicao = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(45))
                .header("User-Agent", "LinhaPropria/0.3");
        if (corpo != null) {
            requisicao.header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(corpo));
        }
        HttpResponse<byte[]> resposta = HttpClient.newHttpClient().send(
                requisicao.build(), HttpResponse.BodyHandlers.ofByteArray());
        if (resposta.statusCode() != 200) throw new IOException("erro " + resposta.statusCode());
        return resposta.body();
    }

    private static Document ler(byte[] dados) throws Exception {
        return DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new ByteArrayInputStream(dados));
    }

    private static String consulta(String caixa) {
        return "[out:xml][timeout:30];(way[highway~\"^(trunk|primary|secondary|tertiary|residential|unclassified|living_street)$\"]"
                + caixa + ";way[building]" + caixa + ";);out geom;";
    }

    public static Document baixarMapa(String caixa) throws Exception {
        File arquivo = new File(CACHE, caixa.replaceAll("[()]", "").replace(',', '_') + ".xml");
        if (arquivo.exists()) return ler(java.nio.file.Files.readAllBytes(arquivo.toPath()));

        String corpo = "data=" + URLEncoder.encode(consulta(caixa), StandardCharsets.UTF_8);
        Exception ultimoErro = null;
        for (String servidor : new String[]{
                "https://overpass-api.de/api/interpreter",
                "https://overpass.private.coffee/api/interpreter"}) {
            long inicio = System.currentTimeMillis();
            try {
                byte[] dados = pedir(servidor, corpo);
                Document documento = ler(dados);
                if (documento.getElementsByTagName("remark").getLength() > 0) {
                    throw new IOException(documento.getElementsByTagName("remark").item(0).getTextContent().trim());
                }
                System.out.println("OK " + servidor + " " + dados.length / 1024
                        + " KB em " + (System.currentTimeMillis() - inicio) / 1000 + " s");
                CACHE.mkdirs();
                java.nio.file.Files.write(arquivo.toPath(), dados);
                return documento;
            } catch (Exception erro) {
                System.out.println("FALHA " + servidor + " em "
                        + (System.currentTimeMillis() - inicio) / 1000 + " s: " + erro);
                ultimoErro = erro;
            }
        }
        throw ultimoErro;
    }

    public static Coordenadas buscarCidade(String nome) throws Exception {
        String url = "https://nominatim.openstreetmap.org/search?format=xml&limit=1&q="
                + URLEncoder.encode(nome, StandardCharsets.UTF_8);
        Document documento = ler(pedir(url, null));
        Element lugar = (Element) documento.getElementsByTagName("place").item(0);
        if (lugar == null) throw new IOException("Cidade não encontrada.");
        return new Coordenadas(Double.parseDouble(lugar.getAttribute("lat")),
                Double.parseDouble(lugar.getAttribute("lon")));
    }
}
