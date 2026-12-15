# Sistemas Operativos — Trabalho Prático

**Grupo 21**  
**Licenciatura em Engenharia Informática — 2.º ano**  
**Ano letivo:** 2026/2027

## Descrição do projeto

Este projeto implementa o problema clássico **Produtor-Consumidor** em Java. Várias threads produtoras criam tarefas e colocam-nas numa fila partilhada de capacidade limitada. As threads consumidoras retiram essas tarefas da fila e processam-nas.

A fila é implementada de raiz, através de um buffer circular, sem recorrer a `BlockingQueue`. A coordenação entre threads é feita explicitamente com `ReentrantLock` e `Condition`, enquanto `AtomicInteger` garante a atribuição de identificadores únicos às tarefas.

Cada tarefa contém um identificador e um valor inteiro. O seu processamento consiste em calcular o quadrado desse valor, usando o tipo `long` para o resultado.

## Estrutura do projeto

```text
so_26-27_g21/
├── src/
│   ├── Task.java          # Modelo de uma tarefa e respetivo processamento
│   ├── TaskQueue.java     # Fila circular limitada e sincronizada
│   ├── Producer.java      # Thread produtora
│   ├── Consumer.java      # Thread consumidora
│   ├── SystemStats.java   # Estatísticas e demonstração de race condition
│   └── Main.java          # Configuração e execução do sistema
├── bin/                  # Ficheiros .class compilados (se incluídos)
└── README.md
```

Todos os ficheiros Java estão diretamente na pasta `src/` e não utilizam declarações `package`.

## Funcionalidades

- Criação de uma ou mais threads produtoras e consumidoras.
- Fila circular partilhada com capacidade limitada.
- Bloqueio dos produtores quando a fila está cheia e dos consumidores quando está vazia.
- Sinalização e terminação controlada: os consumidores terminam quando a produção foi declarada concluída e já não existem tarefas na fila.
- Geração de identificadores únicos para as tarefas através de `AtomicInteger`.
- Registo do número de tarefas produzidas e processadas, incluindo a distribuição por consumidor.
- Medição do tempo total de execução.
- Demonstração de uma race condition através de um contador partilhado atualizado sem exclusão mútua. A classe `SystemStats` inclui também o método `recordProcessedSafeExample()`, que ilustra uma atualização protegida pelo `ReentrantLock`.

## Requisitos

- Java Development Kit (JDK) instalado.
- Terminal ou ambiente de desenvolvimento, como o IntelliJ IDEA.

É possível confirmar a instalação com:

```bash
java -version
javac -version
```

## Compilação

A partir da raiz do projeto, executar:

```bash
mkdir -p bin
javac -encoding UTF-8 -d bin src/*.java
```

## Execução

Para executar com os valores predefinidos:

```bash
java -cp bin Main
```

Por omissão, o programa utiliza:

| Parâmetro | Valor predefinido | Descrição |
|---|---:|---|
| Número de produtores | 2 | Threads responsáveis por criar tarefas |
| Número de consumidores | 2 | Threads responsáveis por processar tarefas |
| Total de tarefas | 20 | Número total de tarefas a produzir |
| Capacidade da fila | 5 | Número máximo de tarefas que a fila pode conter simultaneamente |

### Argumentos da linha de comandos

Também é possível definir os parâmetros ao executar o programa, pela seguinte ordem:

```bash
java -cp bin Main <numProducers> <numConsumers> <totalTasks> <queueCapacity>
```

Por exemplo, para executar com um produtor, dois consumidores, 100 tarefas e uma fila com capacidade 10:

```bash
java -cp bin Main 1 2 100 10
```

Todos os parâmetros devem ser números inteiros positivos. Se algum valor não for válido, o programa apresenta uma mensagem de utilização e termina.

### Demonstração e solução da race condition

O quinto argumento, opcional, escolhe como é atualizado o contador partilhado usado na demonstração da race condition:

```bash
# Sem sincronização (por omissão): com 2 ou mais consumidores perdem-se incrementos
java -cp bin Main 2 2 100000 10

# Com sincronização: o contador é atualizado dentro do ReentrantLock e fica sempre certo
java -cp bin Main 2 2 100000 10 sincronizado
```

No resumo final aparece "Contador SEM sincronização" ou "Contador COM sincronização", com o valor esperado ao lado. Com um só consumidor não há race condition, porque só uma thread atualiza o contador.

## Cenários experimentais

Para comparar diferentes configurações, executar o programa separadamente com os mesmos valores de tarefas e capacidade da fila, alterando apenas o número de produtores e consumidores.

Os quatro cenários considerados são:

| Cenário | Produtores | Consumidores |
|---|---:|---:|
| 1 | 1 | 1 |
| 2 | 2 | 1 |
| 3 | 1 | 2 |
| 4 | 2 | 2 |

Por exemplo, mantendo 20 tarefas e capacidade 5:

```bash
java -cp bin Main 1 1 20 5
java -cp bin Main 2 1 20 5
java -cp bin Main 1 2 20 5
java -cp bin Main 2 2 20 5
```

### Testes automáticos dos cenários

A pasta `testes/` tem um programa que corre os quatro cenários várias vezes e guarda as métricas num CSV:

```bash
javac -encoding UTF-8 -d testes testes/Experiencias.java
java -cp testes Experiencias 20 100000 10 bin testes/resultados.csv
python testes/analise.py testes/resultados.csv
```

O último comando (opcional, requer Python com `pandas` e `matplotlib`) gera as tabelas-resumo e os gráficos.

## Resultados apresentados

No final de cada execução, é apresentado um resumo com:

- Número de tarefas esperadas, produzidas e processadas.
- Número de tarefas processadas por cada consumidor e respetiva soma.
- Valor observado no contador atualizado sem sincronização, comparado com o total de operações esperado.
- Tempo total de execução, em milissegundos.

O contador sem sincronização é usado para evidenciar uma possível race condition. O valor obtido pode variar entre execuções, dependendo do escalonamento das threads; por isso, não é garantido que apresente sempre o mesmo resultado.
