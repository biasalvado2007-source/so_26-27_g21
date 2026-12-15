//TIP To <b>Run</b> code, press <shortcut actionId="Run"/> or
// click the <icon src="AllIcons.Actions.Execute"/> icon in the gutter.
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public class Main {
    public static void main(String[] args) {
        int numProducers = args.length > 0 ? Integer.parseInt(args[0]) : 2;
        int numConsumers = args.length > 1 ? Integer.parseInt(args[1]) : 2;
        int totalTasks = args.length > 2 ? Integer.parseInt(args[2]) : 20;
        int queueCapacity = args.length > 3 ? Integer.parseInt(args[3]) : 5;
        // 5.º argumento opcional: "sincronizado" usa a solução da race condition
        boolean synchronizedCounter = args.length > 4 && args[4].equalsIgnoreCase("sincronizado");

        if (numProducers <= 0 || numConsumers <= 0 || totalTasks <= 0 || queueCapacity <= 0
                || (args.length > 4 && !synchronizedCounter)) {
            System.err.println("Uso: java -cp bin Main <numProducers> <numConsumers> <totalTasks> <queueCapacity> [sincronizado]");
            System.err.println("Os quatro primeiros parâmetros devem ser inteiros positivos.");
            System.err.println("Com \"sincronizado\", o contador partilhado é protegido pelo lock (solução da race condition).");
            return;
        }

        TaskQueue queue = new TaskQueue(queueCapacity);
        SystemStats stats = new SystemStats(numConsumers, synchronizedCounter);
        AtomicInteger taskIdGenerator = new AtomicInteger(1);

        List<Thread> producerThreads = new ArrayList<>();
        List<Thread> consumerThreads = new ArrayList<>();

        long startTime = System.nanoTime();

        for (int i = 0; i < numConsumers; i++) {
            Thread consumerThread = new Thread(new Consumer(i, queue, stats), "Consumer-" + i);
            consumerThreads.add(consumerThread);
            consumerThread.start();
        }

        int baseTasks = totalTasks / numProducers;
        int remainder = totalTasks % numProducers;

        for (int i = 0; i < numProducers; i++) {
            int tasksForProducer = baseTasks + (i < remainder ? 1 : 0);
            Thread producerThread = new Thread(
                    new Producer(i, tasksForProducer, queue, stats, taskIdGenerator),
                    "Producer-" + i
            );
            producerThreads.add(producerThread);
            producerThread.start();
        }

        try {
            for (Thread p : producerThreads) {
                p.join();
            }

            // Só assinala o fim da produção após todos os produtores terminarem
            queue.setProducersFinished();

            for (Thread c : consumerThreads) {
                c.join();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("Execução interrompida: " + e.getMessage());
        }

        long elapsedMillis = (System.nanoTime() - startTime) / 1_000_000;
        stats.printSummary(elapsedMillis, totalTasks);
    }
}