package com.cubeye.method

data class StageInfo(
    val id: String,
    val name: String,
    val description: String,
    val avgMoves: Int = 0,
    val algCount: Int = 0,
)

enum class Method(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val avgMoves: Int,
    val stages: List<StageInfo>,
    val recognition: RecognitionLevel,
) {
    CFOP(
        "cfop", "CFOP", "Cross · F2L · OLL · PLL", 57,
        listOf(
            StageInfo("cross", "Cruz", "4 arestas da face inferior", 8),
            StageInfo("f2l", "F2L", "4 pares canto+aresta", 30),
            StageInfo("oll", "OLL", "Orienta a última camada", 10, 57),
            StageInfo("pll", "PLL", "Permuta a última camada", 12, 21),
        ), RecognitionLevel.FULL
    ),
    ROUX(
        "roux", "Roux", "Blocos · CMLL · LSE", 48,
        listOf(
            StageInfo("fb", "Primeiro bloco", "Bloco 1x2x3 à esquerda", 10),
            StageInfo("sb", "Segundo bloco", "Bloco 1x2x3 à direita", 12),
            StageInfo("cmll", "CMLL", "Cantos da última camada", 10, 42),
            StageInfo("lse", "LSE", "Últimas 6 arestas", 14, 15),
        ), RecognitionLevel.PARTIAL
    ),
    ZZ(
        "zz", "ZZ", "EOLine · F2L · LL", 52,
        listOf(
            StageInfo("eoline", "EOLine", "Orienta arestas + linha DF/DB", 8),
            StageInfo("f2l", "ZZF2L", "Blocos sem rotações", 30),
            StageInfo("ll", "Última camada", "COLL/EPLL ou ZBLL", 14, 493),
        ), RecognitionLevel.PARTIAL
    ),
    LBL(
        "lbl", "Camada por camada", "Método iniciante", 110,
        listOf(
            StageInfo("cross", "Cruz", "Cruz na face inferior", 10),
            StageInfo("corners", "Cantos da 1ª camada", "Cantos inferiores", 20),
            StageInfo("middle", "2ª camada", "Arestas do meio", 30),
            StageInfo("topcross", "Cruz do topo", "Orienta arestas do topo", 10),
            StageInfo("topface", "Face do topo", "Orienta cantos do topo", 15),
            StageInfo("toplayer", "Última camada", "Permuta tudo", 25),
        ), RecognitionLevel.PARTIAL
    ),
    KOCIEMBA(
        "kociemba", "Kociemba", "Solução two-phase quase ótima", 20,
        listOf(
            StageInfo("phase1", "Fase 1", "Reduz ao subgrupo G1", 10),
            StageInfo("phase2", "Fase 2", "Resolve dentro de G1", 10),
        ), RecognitionLevel.FULL
    ),
    PETRUS(
        "petrus", "Petrus", "Blocos · EO · F2L · LL", 55,
        listOf(
            StageInfo("block222", "Bloco 2x2x2", "Construção de bloco"),
            StageInfo("block223", "Bloco 2x2x3", "Expansão do bloco"),
            StageInfo("eo", "EO", "Orientação de arestas"),
            StageInfo("f2l", "F2L", "Últimos pares"),
            StageInfo("ll", "Última camada", "OLL/PLL ou ZBLL"),
        ), RecognitionLevel.CATALOG
    ),
    MEHTA(
        "mehta", "Mehta", "Bloco · 6CO · 6CP · L5EP", 50,
        listOf(
            StageInfo("fb", "Primeiro bloco", "Bloco 1x2x3"),
            StageInfo("belt", "Belt", "Cinto de arestas"),
            StageInfo("6co", "6CO", "Orientação dos 6 cantos"),
            StageInfo("6cp", "6CP", "Permutação dos 6 cantos"),
            StageInfo("l5ep", "L5EP", "5 arestas finais"),
        ), RecognitionLevel.CATALOG
    ),
    APB(
        "apb", "APB", "Bloco 2x2x3 · EO · LXS · ZBLL", 50,
        listOf(
            StageInfo("block", "Bloco 2x2x3", "Bloco + par DF/DB"),
            StageInfo("eo", "EO", "Orientação de arestas"),
            StageInfo("lxs", "LXS", "Último slot estendido"),
            StageInfo("zbll", "ZBLL", "Última camada em 1 alg", 12, 493),
        ), RecognitionLevel.CATALOG
    ),
    LEOR(
        "leor", "LEOR", "Left block · EO · Right block · LL", 50,
        listOf(
            StageInfo("lb", "Left block", "Bloco esquerdo"),
            StageInfo("eo", "EO", "Orientação de arestas"),
            StageInfo("rb", "Right block", "Bloco direito"),
            StageInfo("ll", "Última camada", "ZBLL/COLL"),
        ), RecognitionLevel.CATALOG
    ),
    NAUTILUS(
        "nautilus", "Nautilus", "Blocos · EO · L5C/L5E", 55,
        listOf(
            StageInfo("blocks", "Blocos", "Construção de blocos"),
            StageInfo("eo", "EO", "Orientação de arestas"),
            StageInfo("last", "Última camada", "L5C + L5E"),
        ), RecognitionLevel.CATALOG
    ),
    EIGHT_FIVE_THREE_THREE(
        "8533", "8533", "Método de blocos para iniciantes", 100,
        listOf(
            StageInfo("block", "Blocos", "Construção em camadas"),
            StageInfo("edges", "Arestas", "Inserção de arestas"),
            StageInfo("last", "Última camada", "Passos finais"),
        ), RecognitionLevel.CATALOG
    );

    val stageCount: Int get() = stages.size
}

enum class RecognitionLevel {
    /** Full stage detection and algorithm suggestion. */
    FULL,
    /** Most stages detected, some intuitive steps only. */
    PARTIAL,
    /** Catalog/roadmap only. */
    CATALOG,
}
