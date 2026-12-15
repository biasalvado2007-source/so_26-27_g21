"""
Pessoa 4 — tabelas e gráficos a partir dos CSV gerados por Experiencias.java.

Uso (a partir da raiz do projeto):
    python testes/analise.py testes/resultados.csv [testes/resultados_sem_println.csv]

Gera, na pasta testes/:
    resumo_cenarios.csv          tabela-resumo do programa original
    resumo_sem_println.csv       tabela-resumo da variante de análise (se dada)
    grafico_tempo.png            tempo de execução por cenário
    grafico_race_condition.png   atualizações perdidas no contador sem sincronização
    grafico_consumidores.png     repartição das tarefas entre os 2 consumidores
Requer: pandas, numpy, matplotlib.
"""
import os
import sys

import matplotlib

matplotlib.use("Agg")
import matplotlib.pyplot as plt
import numpy as np
import pandas as pd

ORDEM = ["1P/1C", "2P/1C", "1P/2C", "2P/2C"]
AZUL, LARANJA = "#257de0", "#f47230"
TEXTO, TEXTO2, GRELHA = "#191919", "#666666", "#e6e6e6"

plt.rcParams.update({
    "font.family": "DejaVu Sans", "font.size": 10,
    "text.color": TEXTO, "axes.labelcolor": TEXTO2,
    "xtick.color": TEXTO2, "ytick.color": TEXTO2,
    "axes.edgecolor": GRELHA, "axes.spines.top": False, "axes.spines.right": False,
    "axes.spines.left": False, "axes.grid": True, "axes.grid.axis": "y",
    "grid.color": GRELHA, "grid.linewidth": 0.8, "axes.axisbelow": True,
    "figure.dpi": 100, "savefig.dpi": 200,
})


def resumo(d):
    d = d.copy()
    d["debito"] = d["tarefas"] / (d["tempo_ms"] / 1000)
    d["perdidas_pct"] = 100 * d["atualizacoes_perdidas"] / d["processadas"]
    g = d.groupby("cenario").agg(
        execucoes=("tempo_ms", "size"),
        tempo_medio_ms=("tempo_ms", "mean"),
        desvio_padrao_ms=("tempo_ms", "std"),
        mediana_ms=("tempo_ms", "median"),
        minimo_ms=("tempo_ms", "min"),
        maximo_ms=("tempo_ms", "max"),
        debito_tarefas_s=("debito", "mean"),
        perdidas_media_pct=("perdidas_pct", "mean"),
        perdidas_min_pct=("perdidas_pct", "min"),
        perdidas_max_pct=("perdidas_pct", "max"),
        consumidor0_medio=("consumidor_0", "mean"),
        consumidor1_medio=("consumidor_1", "mean"),
        todas_processadas=("processadas", lambda s: bool((s == d["tarefas"].iloc[0]).all())),
    ).reindex(ORDEM)
    g["ic95_ms"] = 1.96 * g["desvio_padrao_ms"] / np.sqrt(g["execucoes"])
    return g


def grafico_tempo(d1, d2, destino):
    fig, ax = plt.subplots(figsize=(7.2, 4.0))
    x = np.arange(len(ORDEM))
    series = [(d1, "Programa original", AZUL)]
    if d2 is not None:
        series.append((d2, "Variante sem println (só análise)", LARANJA))
    w = 0.36 if len(series) == 2 else 0.5
    for i, (d, nome, cor) in enumerate(series):
        off = (i - (len(series) - 1) / 2) * (w + 0.03)
        g = resumo(d)
        ax.bar(x + off, g["tempo_medio_ms"], w, color=cor, label=nome, zorder=2)
        ax.errorbar(x + off, g["tempo_medio_ms"], yerr=g["ic95_ms"], fmt="none",
                    ecolor=TEXTO, elinewidth=1, capsize=3, zorder=3)
        for xi, c in zip(x, ORDEM):
            ys = d.loc[d["cenario"] == c, "tempo_ms"].to_numpy()
            jit = np.linspace(-w * 0.3, w * 0.3, len(ys))
            ax.scatter(xi + off + jit, ys, s=7, color=TEXTO, alpha=0.35, linewidths=0, zorder=4)
        for xi, v in zip(x, g["tempo_medio_ms"]):
            ax.text(xi + off, v / 2, f"{v:.0f}", ha="center", va="center", color="white",
                    fontsize=9, fontweight="bold", zorder=5)
    ax.set_xticks(x, ORDEM)
    ax.set_ylabel("Tempo total de execução (ms)")
    ax.set_title("Tempo de execução por cenário (média ± IC 95%, pontos = execuções)",
                 loc="left", fontsize=11, color=TEXTO)
    ax.legend(frameon=False, loc="upper left", fontsize=9)
    ax.set_ylim(0, max(d1["tempo_ms"].max(), 0) * 1.15)
    fig.tight_layout()
    fig.savefig(destino)
    plt.close(fig)


def grafico_race(d, destino):
    g = resumo(d)
    fig, ax = plt.subplots(figsize=(7.2, 3.6))
    x = np.arange(len(ORDEM))
    ax.bar(x, g["perdidas_media_pct"], 0.5, color=AZUL, zorder=2)
    for xi, c in zip(x, ORDEM):
        sub = d[d["cenario"] == c]
        ys = 100 * sub["atualizacoes_perdidas"] / sub["processadas"]
        jit = np.linspace(-0.15, 0.15, len(ys))
        ax.scatter(xi + jit, ys, s=7, color=TEXTO, alpha=0.35, linewidths=0, zorder=4)
    for xi, (_, r) in zip(x, g.iterrows()):
        v = r["perdidas_media_pct"]
        txt = "0% (nenhuma)" if r["perdidas_max_pct"] == 0 else f"média {v:.0f}%"
        ax.text(xi, r["perdidas_max_pct"] + 3, txt, ha="center", va="bottom", fontsize=9, color=TEXTO)
    ax.set_xticks(x, ORDEM)
    ax.set_ylim(0, 105)
    ax.set_ylabel("Atualizações perdidas (%)")
    ax.set_title("Race condition: incrementos perdidos no contador sem sincronização",
                 loc="left", fontsize=11, color=TEXTO)
    fig.tight_layout()
    fig.savefig(destino)
    plt.close(fig)


def grafico_consumidores(d, destino):
    sub = d[d["consumidores"] == 2].copy()
    sub["pct0"] = 100 * sub["consumidor_0"] / sub["processadas"]
    cen = [c for c in ORDEM if c in set(sub["cenario"])]
    fig, ax = plt.subplots(figsize=(7.2, 3.4))
    for i, c in enumerate(cen):
        ys = sub.loc[sub["cenario"] == c, "pct0"].to_numpy()
        ax.scatter(ys, np.full(len(ys), i) + np.linspace(-0.12, 0.12, len(ys)),
                   s=40, color=AZUL, edgecolors="white", linewidths=1.5, zorder=3)
    ax.axvline(50, color=TEXTO2, linewidth=1, linestyle="--", zorder=2)
    ax.text(50.8, len(cen) - 0.55, "repartição igual (50%)", fontsize=9, color=TEXTO2)
    ax.set_yticks(range(len(cen)), cen)
    ax.set_ylim(-0.6, len(cen) - 0.4)
    ax.set_xlim(0, 100)
    ax.grid(axis="x", color=GRELHA)
    ax.grid(axis="y", visible=False)
    ax.set_xlabel("Tarefas processadas pelo Consumidor 0 (% do total), uma marca por execução")
    ax.set_title("Repartição das tarefas entre os 2 consumidores", loc="left",
                 fontsize=11, color=TEXTO)
    fig.tight_layout()
    fig.savefig(destino)
    plt.close(fig)


def main():
    if len(sys.argv) < 2:
        print(__doc__)
        sys.exit(1)
    d1 = pd.read_csv(sys.argv[1])
    d2 = pd.read_csv(sys.argv[2]) if len(sys.argv) > 2 else None
    pasta = os.path.dirname(os.path.abspath(sys.argv[1]))

    resumo(d1).round(1).to_csv(os.path.join(pasta, "resumo_cenarios.csv"))
    if d2 is not None:
        resumo(d2).round(1).to_csv(os.path.join(pasta, "resumo_sem_println.csv"))

    grafico_tempo(d1, d2, os.path.join(pasta, "grafico_tempo.png"))
    grafico_race(d1, os.path.join(pasta, "grafico_race_condition.png"))
    grafico_consumidores(d1, os.path.join(pasta, "grafico_consumidores.png"))
    print(resumo(d1).round(1).to_string())
    if d2 is not None:
        print(resumo(d2).round(1).to_string())


if __name__ == "__main__":
    main()
