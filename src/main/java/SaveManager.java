import java.io.*;

/** Centraliza o salvamento sem alterar o formato serializado da versão anterior. */
public final class SaveManager {
    private SaveManager() {}

    public static void salvar(File arquivo, LinhaPropria.Estado estado) throws IOException {
        try (ObjectOutputStream saida = new ObjectOutputStream(new FileOutputStream(arquivo))) {
            saida.writeObject(estado);
        }
    }

    public static LinhaPropria.Estado carregar(File arquivo) throws IOException, ClassNotFoundException {
        try (ObjectInputStream entrada = new ObjectInputStream(new FileInputStream(arquivo))) {
            return (LinhaPropria.Estado) entrada.readObject();
        }
    }
}
