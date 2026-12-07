import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.Scanner;

public class Principal {
    private static final String DIR_INSTANCIAS = "instancias";
    private static final String DIR_RELATORIOS = "relatorios";

    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);
        long timeoutMs = 300000;
        int numExecucoes = 10;

        new File(DIR_INSTANCIAS).mkdirs();
        new File(DIR_RELATORIOS).mkdirs();

        while (true) {
            System.out.println("\n=======================================================");
            System.out.println("  EXECUCAO META-HEURISTICA TABUCOL - COLORACAO GRAFOS  ");
            System.out.println("=======================================================");
            System.out.println("1 - Executar todas as instancias da pasta");
            System.out.println("2 - Selecionar e resolver uma instancia da pasta '" + DIR_INSTANCIAS + "/'");
            System.out.println("3 - Configurar tempo limite por execucao (Atual: " + (timeoutMs / 1000) + " s)");
            System.out.println("4 - Configurar numero de execucoes por instancia (Atual: " + numExecucoes + ")");
            System.out.println("0 - Encerrar");
            System.out.print("Opcao: ");

            String opcao = sc.nextLine().trim();

            if (opcao.equals("0")) {
                System.out.println("Programa finalizado.");
                break;
            } else if (opcao.equals("2")) {
                File[] listaArquivos = listarArquivosInstancia();
                if (listaArquivos == null || listaArquivos.length == 0) {
                    exibirAvisoPastaVazia();
                    continue;
                }

                System.out.println("\n--- Casos de teste encontrados na pasta '" + DIR_INSTANCIAS + "/' ---");
                for (int i = 0; i < listaArquivos.length; i++) {
                    System.out.printf("[%d] %s\n", (i + 1), listaArquivos[i].getName());
                }
                System.out.print("Escolha o numero do caso de teste (0 para cancelar): ");

                try {
                    int idx = Integer.parseInt(sc.nextLine().trim());
                    if (idx < 1 || idx > listaArquivos.length) {
                        continue;
                    }

                    File arquivoSelecionado = listaArquivos[idx - 1];
                    Grafo grafo = new Grafo();

                    System.out.println("\nProcessando '" + arquivoSelecionado.getName() + "' (" + numExecucoes + " execucoes)...");
                    if (grafo.carregarArquivoDIMACS(arquivoSelecionado)) {
                        String textoRelatorio = executarExperimentoInstancia(grafo, numExecucoes, timeoutMs);
                        System.out.println("\n" + textoRelatorio);

                        String nomeSemExtensao = arquivoSelecionado.getName().replaceFirst("[.][^.]+$", "");
                        salvarArquivoRelatorio("relatorio_tabu_" + nomeSemExtensao + ".txt", textoRelatorio);
                    }
                } catch (NumberFormatException e) {
                    System.out.println("Entrada invalida.");
                }

            } else if (opcao.equals("1")) {
                File[] listaArquivos = listarArquivosInstancia();
                if (listaArquivos == null || listaArquivos.length == 0) {
                    exibirAvisoPastaVazia();
                    continue;
                }

                StringBuilder relatorioUnificado = new StringBuilder();
                for(File arq : listaArquivos) {
                    System.out.println("Resolvendo com Busca Tabu: " + arq.getName() + " (" + numExecucoes + " execucoes)...");
                    Grafo grafo = new Grafo();
                    if (grafo.carregarArquivoDIMACS(arq)) {
                        String rel = executarExperimentoInstancia(grafo, numExecucoes, timeoutMs);
                        System.out.println(rel);
                        relatorioUnificado.append(rel).append("\n\n");
                    }
                }
                salvarArquivoRelatorio("relatorio_tabu_bateria_completa.txt", relatorioUnificado.toString());
                break;

            } else if (opcao.equals("3")) {
                try {
                    System.out.print("Informe o novo tempo limite em segundos: ");
                    long seg = Long.parseLong(sc.nextLine().trim());
                    if (seg > 0) {
                        timeoutMs = seg * 1000;
                        System.out.println("Tempo limite ajustado para " + seg + " segundos.");
                    }
                } catch (NumberFormatException e) {
                    System.out.println("Valor invalido.");
                }

            } else if (opcao.equals("4")) {
                try {
                    System.out.print("Informe o numero de execucoes por instancia (ex: 10): ");
                    int n = Integer.parseInt(sc.nextLine().trim());
                    if (n > 0) {
                        numExecucoes = n;
                        System.out.println("Numero de execucoes ajustado para " + n + ".");
                    }
                } catch (NumberFormatException e) {
                    System.out.println("Valor invalido.");
                }

            } else {
                System.out.println("Opcao inexistente.");
            }
        }
        sc.close();
    }

    private static String executarExperimentoInstancia(Grafo grafo, int numExecucoes, long timeoutMs) {
        int[] coresPorExecucao = new int[numExecucoes];
        long[] temposPorExecucao = new long[numExecucoes];

        int melhorCoresGlobal = Integer.MAX_VALUE;
        int[] melhorSolucaoGlobal = null;
        boolean melhorValida = false;
        int coresWelshPowell = 0;

        long somaCores = 0;
        long somaTempos = 0;
        long somaIteracoes = 0;
        int qtdTimeouts = 0;

        for(int exec = 0; exec < numExecucoes; exec++) {
            long semente = exec + 1;
            AlgoritmoTabuCol tabu = new AlgoritmoTabuCol(grafo, timeoutMs, semente);
            tabu.executarBuscaTabu();

            int cores = tabu.getMenorNumCores();
            long tempo = tabu.getTempoExecucaoMs();

            coresPorExecucao[exec] = cores;
            temposPorExecucao[exec] = tempo;
            coresWelshPowell = tabu.getCoresIniciaisWelshPowell();

            somaCores += cores;
            somaTempos += tempo;
            somaIteracoes += tabu.getIteracoesTotais();
            if (tabu.isParouPorTimeout()) {
                qtdTimeouts++;
            }

            if (cores < melhorCoresGlobal) {
                melhorCoresGlobal = cores;
                melhorSolucaoGlobal = tabu.getMelhorSolucao();
                melhorValida = tabu.conferirSolucao();
            }
        }

        int vezesMelhorAlcancada = 0;
        for(int c : coresPorExecucao) {
            if (c == melhorCoresGlobal) {
                vezesMelhorAlcancada++;
            }
        }

        double mediaCores = (double) somaCores / numExecucoes;
        double tempoMedioMs = (double) somaTempos / numExecucoes;
        double mediaIteracoes = (double) somaIteracoes / numExecucoes;

        String dataAtual = new SimpleDateFormat("dd/MM/yyyy HH:mm:ss").format(new Date());
        int nVertices = grafo.getNumVertices();

        StringBuilder rel = new StringBuilder();
        rel.append("======================================================================\n");
        rel.append("Arquivo de Instancia               : ").append(grafo.getNomeInstancia()).append("\n");
        rel.append("Data/Hora                          : ").append(dataAtual).append("\n");
        rel.append("Total de Vertices (|V|)            : ").append(nVertices).append("\n");
        rel.append("Total de Arestas  (|E|)            : ").append(grafo.getNumArestas()).append("\n");
        rel.append("Numero de Execucoes (Sementes 1..N): ").append(numExecucoes).append("\n");
        rel.append("----------------------------------------------------------------------\n");
        rel.append("ESTATISTICAS DAS EXECUCOES:\n");
        rel.append("Cores Iniciais (Welsh-Powell)      : ").append(coresWelshPowell).append(" cores\n");
        rel.append("Melhor Solucao Obtida              : ").append(melhorCoresGlobal).append(" cores\n");
        rel.append(String.format("Media das Melhores Solucoes        : %.2f cores\n", mediaCores));
        rel.append(String.format("Vezes que a Melhor foi Alcancada   : %d de %d (%.1f%%)\n",
                vezesMelhorAlcancada, numExecucoes, (100.0 * vezesMelhorAlcancada / numExecucoes)));
        rel.append(String.format("Tempo Medio de Execucao            : %.2f ms\n", tempoMedioMs));
        rel.append(String.format("Media de Iteracoes                 : %.0f\n", mediaIteracoes));
        rel.append("Execucoes com Timeout              : ").append(qtdTimeouts).append(" de ").append(numExecucoes).append("\n");
        rel.append("Verificacao da Melhor Solucao      : ").append(melhorValida ? "VALIDA (Sem conflitos de cor)" : "INVALIDA").append("\n");
        rel.append("----------------------------------------------------------------------\n");
        rel.append("DETALHAMENTO POR EXECUCAO (Cores / Tempo):\n");
        for (int i = 0; i < numExecucoes; i++) {
            rel.append(String.format("Exec %2d (seed %2d): %2d cores (%d ms)\n",
                    (i + 1), (i + 1), coresPorExecucao[i], temposPorExecucao[i]));
        }
        rel.append("----------------------------------------------------------------------\n");
        /*rel.append("CONFIGURACAO DA MELHOR SOLUCAO (Vertice -> Cor):\n");
        if(melhorSolucaoGlobal != null) {
            for (int i = 0; i < nVertices; i++) {
                rel.append(String.format("V%-4d -> Cor %-2d", (i + 1), melhorSolucaoGlobal[i]));
                if((i + 1) % 5 == 0 || i == nVertices - 1) {
                    rel.append("\n");
                } else{
                    rel.append(" | ");
                }
            }
        }*/
        rel.append("======================================================================\n");
        return rel.toString();
    }

    private static File[] listarArquivosInstancia() {
        File dir = new File(DIR_INSTANCIAS);
        File[] arquivos = dir.listFiles((d, nome) -> nome.endsWith(".col") || nome.endsWith(".txt"));
        if (arquivos != null) {
            Arrays.sort(arquivos);
        }
        return arquivos;
    }

    private static void exibirAvisoPastaVazia() {
        System.out.println("\n[!] Nenhuma instancia (.col ou .txt) encontrada em '" + DIR_INSTANCIAS + "/'.");
        System.out.println("Adicione arquivos da literatura DIMACS na pasta ou execute 'java GeradorInstancias'.");
    }

    private static void salvarArquivoRelatorio(String nomeArquivo, String conteudo) {
        File destino = new File(DIR_RELATORIOS, nomeArquivo);
        try (PrintWriter pw = new PrintWriter(new FileWriter(destino))) {
            pw.print(conteudo);
            System.out.println(">>> Relatorio gravado em arquivo: " + destino.getPath());
        } catch (IOException e) {
            System.out.println("Erro ao gravar arquivo de relatorio: " + e.getMessage());
        }
    }
}