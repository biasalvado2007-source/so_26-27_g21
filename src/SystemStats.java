import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

public class SystemStats {
    private final Lock lock = new ReentrantLock();

    private int totalProduced = 0;
    private int totalProcessed = 0;
    private final int[] processedByConsumer;

    // Variável partilhada propositadamente sem sincronização para demonstrar race condition
    private int unsafeCounter = 0;

    // false (por omissão): o contador é atualizado sem exclusão mútua (demonstração da race condition)
    // true: o contador é atualizado dentro do lock (solução da race condition)
    private final boolean synchronizedCounter;

    public SystemStats(int numConsumers) {
        this(numConsumers, false);
    }

    public SystemStats(int numConsumers, boolean synchronizedCounter) {
        if (numConsumers <= 0) {
            throw new IllegalArgumentException("O número de consumidores deve ser superior a 0.");
        }
        this.processedByConsumer = new int[numConsumers];
        this.synchronizedCounter = synchronizedCounter;
    }

    public void recordProduced() {
        lock.lock();
        try {
            totalProduced++;
        } finally {
            lock.unlock();
        }
    }

    public void recordProcessed(int consumerIndex) {
        lock.lock();
        try {
            totalProcessed++;
            if (consumerIndex >= 0 && consumerIndex < processedByConsumer.length) {
                processedByConsumer[consumerIndex]++;
            }
        } finally {
            lock.unlock();
        }

        if (synchronizedCounter) {
            // Solução: a mesma atualização feita com exclusão mútua
            recordProcessedSafeExample();
        } else {
            // Demonstração de race condition: leitura, cedência de CPU e escrita fora de exclusão mútua
            int current = unsafeCounter;
            Thread.yield();
            unsafeCounter = current + 1;
        }
    }

    // Exemplo da mesma atualização com sincronização (correção da race condition)
    public void recordProcessedSafeExample() {
        lock.lock();
        try {
            unsafeCounter++;
        } finally {
            lock.unlock();
        }
    }

    public void printSummary(long elapsedMillis, int expectedTasks) {
        lock.lock();
        try {
            System.out.println("\n=== RESUMO DE EXECUÇÃO ===");
            System.out.println("Tarefas esperadas:               " + expectedTasks);
            System.out.println("Tarefas produzidas:              " + totalProduced);
            System.out.println("Tarefas processadas:             " + totalProcessed);

            int sumPerConsumer = 0;
            for (int i = 0; i < processedByConsumer.length; i++) {
                System.out.println("  - Consumidor " + i + ":             " + processedByConsumer[i]);
                sumPerConsumer += processedByConsumer[i];
            }

            System.out.println("Soma por consumidor:             " + sumPerConsumer);
            String counterLabel = synchronizedCounter
                    ? "Contador COM sincronização:      "
                    : "Contador SEM sincronização:      ";
            System.out.println(counterLabel + unsafeCounter + " (esperado: " + totalProcessed + ")");
            System.out.println("Tempo total de execução (ms):    " + elapsedMillis);
            System.out.println("================================");
        } finally {
            lock.unlock();
        }
    }
}