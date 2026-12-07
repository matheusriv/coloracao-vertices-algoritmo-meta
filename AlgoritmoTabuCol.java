import java.util.Arrays;
import java.util.Random;

public class AlgoritmoTabuCol {

    private Grafo grafo;
    private int nVertices;
    private boolean[][] matAdj;
    private int[] melhorSolucao;
    private int menorNumCores;
    private int coresIniciaisWelshPowell;
    private long iteracoesTotais;
    private long instanteInicial;
    private long tempoExecucaoMs;
    private long timeoutMs;
    private boolean parouPorTimeout;
    private Random rng;

    public AlgoritmoTabuCol(Grafo grafo, long timeoutMs, long semente) {
        this.grafo = grafo;
        this.nVertices = grafo.getNumVertices();
        this.matAdj = grafo.getMatAdj();
        this.timeoutMs = timeoutMs;
        this.melhorSolucao = new int[nVertices];
        this.rng = new Random(semente);
    }

    public void executarBuscaTabu() {
        this.iteracoesTotais = 0;
        this.parouPorTimeout = false;
        this.instanteInicial = System.currentTimeMillis();

        int[] corAtual = gerarSolucaoInicialWelshPowell();
        this.menorNumCores = obterMaiorCor(corAtual);
        this.coresIniciaisWelshPowell = this.menorNumCores;
        System.arraycopy(corAtual, 0, melhorSolucao, 0, nVertices);

        int maxIteracoesPorK = 100000;

        while (menorNumCores > 1) {
            if(System.currentTimeMillis() - instanteInicial > timeoutMs) {
                parouPorTimeout = true;
                break;
            }

            int kAlvo = menorNumCores - 1;
            int[] tentativa = Arrays.copyOf(melhorSolucao, nVertices);

            for(int v = 0; v < nVertices; v++) {
                if(tentativa[v] > kAlvo) {
                    tentativa[v] = rng.nextInt(kAlvo) + 1;
                }
            }

            boolean conseguiu = otimizarComTabu(tentativa, kAlvo, maxIteracoesPorK);
            if(conseguiu) {
                menorNumCores = kAlvo;
                System.arraycopy(tentativa, 0, melhorSolucao, 0, nVertices);
            } else {
                break;
            }
        }

        this.tempoExecucaoMs = System.currentTimeMillis() - instanteInicial;
    }

    private boolean otimizarComTabu(int[] cor, int k, int maxIter) {
        int[][] conflitos = new int[nVertices][k + 1] ;
        int totalConflitos = 0;

        for(int u = 0; u < nVertices; u++) {
            for(int v = u + 1; v < nVertices; v++) { 
                if(matAdj[u][v]) {
                    conflitos[u][cor[v]]++;
                    conflitos[v][cor[u]]++;
                    if(cor[u] == cor[v]) {
                        totalConflitos++;
                    }
                }
            }
        }

        if(totalConflitos == 0) return true;

        int[][] listaTabu = new int[nVertices][k + 1];
        int melhorConflitoNesteK = totalConflitos;

        for (int iter = 1; iter <= maxIter; iter++) {
            if((iter & 255) == 0 && System.currentTimeMillis() - instanteInicial > timeoutMs) {
                parouPorTimeout = true;
                return false;
            }

            iteracoesTotais++;

            int melhorV = -1;
            int melhorNovaCor = -1;
            int melhorDelta = Integer.MAX_VALUE;
            int empates = 0;

            for (int v = 0; v < nVertices; v++) {
                int cAtual = cor[v];
                if(conflitos[v][cAtual] == 0) continue;

                for (int cNova = 1; cNova <= k; cNova++) {
                    if(cNova == cAtual) continue;

                    int delta = conflitos[v][cNova] - conflitos[v][cAtual];
                    boolean ehTabu = listaTabu[v][cNova] > iter;
                    boolean aspiracao = (totalConflitos + delta < melhorConflitoNesteK);

                    if(!ehTabu || aspiracao) {
                        if(delta < melhorDelta) {
                            melhorDelta = delta;
                            melhorV = v;
                            melhorNovaCor = cNova;
                            empates = 1;
                        } else if(delta == melhorDelta) {
                            empates++;
                            if(rng.nextInt(empates) == 0) {
                                melhorV = v;
                                melhorNovaCor = cNova;
                            }
                        }
                    }
                }
            }

            if(melhorV == -1) {
                return false;
            }

            int corAntiga = cor[melhorV];
            cor[melhorV] = melhorNovaCor;
            totalConflitos += melhorDelta;

            int duracaoTabu = (int) (0.6 * totalConflitos) + rng.nextInt(10) + 1;
            listaTabu[melhorV][corAntiga] = iter + duracaoTabu;

            for (int u = 0; u < nVertices; u++) {
                if (matAdj[melhorV][u]) {
                    conflitos[u][corAntiga]--;
                    conflitos[u][melhorNovaCor]++;
                }
            }

            if (totalConflitos < melhorConflitoNesteK) {
                melhorConflitoNesteK = totalConflitos;
            }

            if (totalConflitos == 0) {
                return true;
            }
        }

        return false;
    }

    private int[] gerarSolucaoInicialWelshPowell() {
        Integer[] ordem = new Integer[nVertices];
        for (int i = 0; i < nVertices; i++) {
            ordem[i] = i;
        }

        Arrays.sort(ordem, (a, b) -> Integer.compare(grafo.getGrau(b), grafo.getGrau(a)));

        int[] cor = new int[nVertices];
        int corAtual = 0;
        int coloridos = 0;

        while (coloridos < nVertices) {
            corAtual++;
            boolean[] indisponivel = new boolean[nVertices];

            for(int i = 0; i < nVertices; i++) {
                int v = ordem[i];
                if (cor[v] == 0 && !indisponivel[v]) {
                    cor[v] = corAtual;
                    coloridos++;

                    for(int u = 0; u < nVertices; u++){
                        if (matAdj[v][u]) {
                            indisponivel[u] = true;
                        }
                    }
                }
            }
        }

        return cor;
    }

    private int obterMaiorCor(int[] cor) {
        int max = 0;
        for(int c : cor)  {
            if (c > max) max = c;
        }
        return max;
    }

    public boolean conferirSolucao() {
        for(int u = 0; u < nVertices; u++) {
            if (melhorSolucao[u] <= 0 || melhorSolucao[u] > menorNumCores) {
                return false;
            }
            for(int v = u + 1; v < nVertices; v++) {
                if (matAdj[u][v] && melhorSolucao[u] == melhorSolucao[v]) {
                    return false;
                }
            }
        }
        return true;
    }

    public int getMenorNumCores() {
        return menorNumCores;
    }

    public int getCoresIniciaisWelshPowell() {
        return coresIniciaisWelshPowell;
    }

    public long getTempoExecucaoMs() {
        return tempoExecucaoMs;
    }

    public long getIteracoesTotais() {
        return iteracoesTotais; 
    }

    public int[] getMelhorSolucao() {
        return Arrays.copyOf(melhorSolucao, nVertices) ;
    }

    public boolean isParouPorTimeout() {
        return parouPorTimeout;
    }
}