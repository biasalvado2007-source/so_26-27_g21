import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pessoa 4 — Experiências e análise de desempenho.
 *
 * Corre o programa principal (Main) nos 4 cenários (1P/1C, 2P/1C, 1P/2C, 2P/2C),
 * com o mesmo total de tarefas e a mesma capacidade da fila, várias vezes cada,
 * e guarda as métricas do resumo final num ficheiro CSV.
 *
 * Cada execução é um processo Java novo, para que nenhuma execução aqueça a JVM
 * da seguinte. As repetições são intercaladas (1P/1C, 2P/1C, 1P/2C, 2P/2C, 1P/1C, ...)
 * para que uma variação de carga da máquina não afete só um cenário.
 *
 * Compilação (a partir da raiz do projeto):
 *   javac -encoding UTF-8 -d bin src/*.java
 *   javac -encoding UTF-8 -d testes testes/Experiencias.java
 *
 * Execução:
 *   java -cp testes Experiencias [repeticoes] [totalTarefas] [capacidadeFila] [classpathDoMain] [ficheiroCsv]
 *   Valores por omissão: 20 100000 10 bin testes/resultados.csv
 */
public class Experiencias {

    private static final int[][] CENARIOS = {
            {1, 1},
            {2, 1},
            {1, 2},
            {2, 2},
    };

    private static final Pattern NUMERO = Pattern.compile("(-?\\d+)");
    private static final Pattern CONTADOR = Pattern.compile(":\\s*(\\d+)\\s*\\(esperado:\\s*(\\d+)\\)");

    public static void main(String[] args) throws Exception {
        int repeticoes = args.length > 0 ? Integer.parseInt(args[0]) : 20;
        int totalTarefas = args.length > 1 ? Integer.parseInt(args[1]) : 100_000;
        int capacidade = args.length > 2 ? Integer.parseInt(args[2]) : 10;
        String classpath = args.length > 3 ? args[3] : "bin";
        String ficheiroCsv = args.length > 4 ? args[4] : "testes" + File.separator + "resultados.csv";

        String java = System.getProperty("java.home") + File.separator + "bin" + File.separator + "java";

        System.out.println("Repetições por cenário: " + repeticoes);
        System.out.println("Total de tarefas: " + totalTarefas + " | Capacidade da fila: " + capacidade);
        System.out.println("Processadores disponíveis: " + Runtime.getRuntime().availableProcessors());
        System.out.println("Java: " + System.getProperty("java.version"));

        try (PrintWriter csv = new PrintWriter(ficheiroCsv, StandardCharsets.UTF_8)) {
            csv.println("cenario,produtores,consumidores,repeticao,tarefas,capacidade,produzidas,processadas,"
                    + "consumidor_0,consumidor_1,contador_sem_sync,atualizacoes_perdidas,tempo_ms");

            for (int rep = 1; rep <= repeticoes; rep++) {
                for (int[] c : CENARIOS) {
                    int p = c[0];
                    int k = c[1];
                    Resultado r = correr(java, classpath, p, k, totalTarefas, capacidade);
                    String nome = p + "P/" + k + "C";
                    int perdidas = r.esperadoContador - r.contadorSemSync;

                    csv.printf("%s,%d,%d,%d,%d,%d,%d,%d,%d,%s,%d,%d,%d%n",
                            nome, p, k, rep, totalTarefas, capacidade,
                            r.produzidas, r.processadas,
                            r.porConsumidor.get(0),
                            r.porConsumidor.size() > 1 ? String.valueOf(r.porConsumidor.get(1)) : "",
                            r.contadorSemSync, perdidas, r.tempoMs);
                    csv.flush();

                    System.out.printf("rep %2d  %-6s  tempo=%5d ms  processadas=%d  contador=%d (perdidas=%d)%n",
                            rep, nome, r.tempoMs, r.processadas, r.contadorSemSync, perdidas);
                }
            }
        }
        System.out.println("Resultados guardados em " + ficheiroCsv);
    }

    private static Resultado correr(String java, String classpath, int p, int k, int tarefas, int capacidade)
            throws IOException, InterruptedException {
        ProcessBuilder pb = new ProcessBuilder(java,
                "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8",
                "-cp", classpath, "Main",
                String.valueOf(p), String.valueOf(k), String.valueOf(tarefas), String.valueOf(capacidade));
        pb.redirectErrorStream(true);

        // A saída vai para um ficheiro temporário: assim este programa não disputa o CPU
        // com o Main enquanto ele corre (ler a saída em simultâneo distorcia os tempos).
        File saida = File.createTempFile("so_g21_", ".txt");
        saida.deleteOnExit();
        pb.redirectOutput(saida);
        Process processo = pb.start();
        int codigo = processo.waitFor();

        // O Main escreve uma linha por tarefa; só interessa o resumo final (últimas linhas).
        Deque<String> ultimas = new ArrayDeque<>();
        try (BufferedReader in = new BufferedReader(
                new InputStreamReader(new FileInputStream(saida), StandardCharsets.UTF_8))) {
            String linha;
            while ((linha = in.readLine()) != null) {
                ultimas.addLast(linha);
                if (ultimas.size() > 20) {
                    ultimas.removeFirst();
                }
            }
        }
        saida.delete();
        if (codigo != 0) {
            throw new IllegalStateException("Main terminou com código " + codigo + ": " + ultimas);
        }
        return lerResumo(new ArrayList<>(ultimas));
    }

    private static Resultado lerResumo(List<String> linhas) {
        Resultado r = new Resultado();
        for (String linha : linhas) {
            String l = linha.trim();
            if (l.startsWith("Tarefas produzidas")) {
                r.produzidas = ultimoNumero(l);
            } else if (l.startsWith("Tarefas processadas")) {
                r.processadas = ultimoNumero(l);
            } else if (l.startsWith("- Consumidor")) {
                r.porConsumidor.add(ultimoNumero(l));
            } else if (l.startsWith("Contador SEM")) {
                Matcher m = CONTADOR.matcher(l);
                if (!m.find()) {
                    throw new IllegalStateException("Linha do contador inesperada: " + l);
                }
                r.contadorSemSync = Integer.parseInt(m.group(1));
                r.esperadoContador = Integer.parseInt(m.group(2));
            } else if (l.startsWith("Tempo total")) {
                r.tempoMs = ultimoNumero(l);
            }
        }
        if (r.tempoMs < 0 || r.porConsumidor.isEmpty()) {
            throw new IllegalStateException("Resumo não encontrado na saída: " + linhas);
        }
        return r;
    }

    private static int ultimoNumero(String linha) {
        Matcher m = NUMERO.matcher(linha);
        int valor = -1;
        while (m.find()) {
            valor = Integer.parseInt(m.group(1));
        }
        return valor;
    }

    private static class Resultado {
        int produzidas = -1;
        int processadas = -1;
        final List<Integer> porConsumidor = new ArrayList<>();
        int contadorSemSync = -1;
        int esperadoContador = -1;
        int tempoMs = -1;
    }
}
