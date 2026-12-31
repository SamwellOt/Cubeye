package com.cubeye.method

import com.cubeye.alg.AlgRepository
import com.cubeye.alg.CaseRecognizer
import com.cubeye.cube.CubieCube
import com.cubeye.cube.FaceletCube
import com.cubeye.cube.Moves
import com.cubeye.cube.Notation
import com.cubeye.solver.Kociemba

data class CoachReport(
    val method: Method,
    val stageIndex: Int,
    val stageName: String,
    val title: String,
    val description: String,
    val formula: String?,
    val alternatives: List<String> = emptyList(),
    val caseName: String? = null,
    val solved: Boolean = false,
    val hint: String? = null,
    val substeps: List<String> = emptyList(),
    val learnSetId: String? = null,
    val learnCaseId: String? = null,
    /** True when this step is the two-phase fallback for the rest of the solve. */
    val fallback: Boolean = false,
)

/**
 * The "coach": looks at the current state, decides which stage of the chosen
 * method the user is in, and returns the formula for the next step.
 */
class CoachEngine(private val repo: AlgRepository) {
    private val recognizer = CaseRecognizer(repo)
    private val f2l = F2lSolver(repo)

    private val cornerNames = listOf("URF", "UFL", "ULB", "UBR", "DFR", "DLF", "DBL", "DBR")
    private val edgeNames = listOf("UR", "UF", "UL", "UB", "DR", "DF", "DL", "DB", "FR", "FL", "BL", "BR")

    fun analyze(cube: FaceletCube, method: Method): CoachReport {
        val c = runCatching { cube.toCubie() }.getOrNull()
            ?: return CoachReport(method, 0, method.stages.first().name, "Estado inválido",
                "Não foi possível ler o cubo. Revise as cores.", null)
        if (c.isSolved()) {
            return CoachReport(method, method.stageCount - 1, "Resolvido", "Cubo resolvido!",
                "Nada a fazer. Escaneie outro estado ou treine um algoritmo.", null,
                solved = true)
        }
        return when (method) {
            Method.CFOP -> cfop(c)
            Method.ROUX -> roux(c)
            Method.ZZ -> zz(c)
            Method.LBL -> lbl(c)
            Method.KOCIEMBA -> kociemba(cube, c)
            else -> roadmap(method)
        }
    }

    /**
     * Full list of formulas from the current state until the cube is solved.
     *
     * Each step is found by running [analyze] on the *simulated* state after the
     * previous formula, so the user can follow the whole plan without scanning
     * the cube again between stages. The first element is the current step; the
     * loop stops as soon as a stage has no deterministic formula (intuitive
     * steps) or the cube is solved.
     */
    fun plan(cube: FaceletCube, method: Method, maxSteps: Int = 16): List<CoachReport> {
        if (method.recognition == RecognitionLevel.CATALOG) return emptyList()
        val steps = ArrayList<CoachReport>()
        var state = cube
        var guard = 0
        while (guard++ < maxSteps) {
            val report = analyze(state, method)
            if (report.solved) break
            val formula = report.formula?.takeIf { it.isNotBlank() }
            if (formula == null) {
                // The method has no deterministic formula here (intuitive block
                // or an unrecognised last-layer case). Offer the two-phase
                // solution for the remainder so the user can still finish
                // without scanning the cube again.
                val tail = runCatching { Kociemba.solveBest(state) }.getOrNull()
                if (tail != null && tail.moveCount > 0) {
                    steps += report.copy(
                        title = "Finalizar daqui com two-phase",
                        description = "Esta etapa do método não tem uma fórmula única " +
                            "(passo intuitivo ou caso não reconhecido). A sequência abaixo " +
                            "resolve o restante a partir do estado atual.",
                        formula = tail.alg(),
                        alternatives = emptyList(),
                        caseName = null,
                        learnSetId = null,
                        learnCaseId = null,
                        hint = "Solução two-phase com ${tail.moveCount} movimentos para o restante.",
                        fallback = true,
                    )
                }
                break
            }
            steps += report
            val next = runCatching {
                FaceletCube.fromCubie(Notation.applyWithRotationUndo(state, formula).toCubie())
            }.getOrNull() ?: break
            // Guard against a formula that would not change the state: recomputing
            // it on the next iteration would loop forever.
            if (next.toFaceletString() == state.toFaceletString()) break
            state = next
        }
        return steps
    }

    // ------------------------------------------------------------------

    private fun cfop(c: CubieCube): CoachReport {
        if (!Predicates.crossSolved(c)) {
            val sol = StageSolvers.solveCross(c)?.joinToString(" ")
            val done = (4..7).count { c.ep[it] == it && c.eo[it] == 0 }
            return CoachReport(
                Method.CFOP, 0, "Cruz", "Monte a cruz",
                "Coloque as 4 arestas da face inferior nos seus lugares. " +
                    "A cruz é a base de todo o CFOP.",
                sol,
                hint = if (sol == null) "Não encontrei uma sequência; verifique o estado." else
                    "Solução mais curta para a cruz (${sol.split(" ").size} movimentos)."
            )
        }
        if (!Predicates.f2lSolved(c)) {
            val solvedPairs = (0..3).count { F2lSolver.slotSolved(c, it) }
            val sol = f2l.solve(c)
            val slotName = sol?.let { F2lSolver.slotName(it.slot) } ?: "próximo par"
            return CoachReport(
                Method.CFOP, 1, "F2L", "Insira o par $slotName",
                "Encontre o canto e a aresta do par, junte-os e insira no slot. " +
                    "A busca testa os algoritmos de F2L e mantém a cruz e os pares já resolvidos.",
                sol?.formula,
                hint = if (sol == null) "Nenhum par pôde ser resolvido sem quebrar a cruz." else
                    "${sol.moveCount} movimentos · ${solvedPairs}/4 pares prontos."
            )
        }
        if (!Predicates.ollSolved(c)) {
            val r = recognizer.recognize(c, "oll")
            return CoachReport(
                Method.CFOP, 2, "OLL", r?.case?.title ?: "Orientar a última camada",
                "Deixe toda a face de cima com a mesma cor. " +
                    "Reconhecimento pela face U e pelas laterais.",
                r?.formula, alternatives = r?.alternatives ?: emptyList(),
                caseName = r?.case?.title,
                learnSetId = "oll", learnCaseId = r?.case?.id,
                hint = if (r == null) "Segure o cubo com a última camada para cima e escaneie U + duas faces laterais." else null
            )
        }
        if (!c.isSolved()) {
            aufStep(c, Method.CFOP, 3, "PLL")?.let { return it }
            val r = recognizer.recognize(c, "pll")
            return CoachReport(
                Method.CFOP, 3, "PLL", r?.case?.title ?: "Permutar a última camada",
                "Troque as peças da última camada sem desorientar nada. " +
                    "É o último passo do CFOP.",
                r?.formula, alternatives = r?.alternatives ?: emptyList(),
                caseName = r?.case?.title,
                learnSetId = "pll", learnCaseId = r?.case?.id,
                hint = if (r == null) "Última camada ainda não reconhecida; confira as cores." else null
            )
        }
        return CoachReport(Method.CFOP, 3, "PLL", "Resolvido", "CFOP concluído.", null, solved = true)
    }

    private fun roux(c: CubieCube): CoachReport {
        if (!Predicates.rouxFirstBlockSolved(c)) {
            val missing = blockMissing(c, intArrayOf(5, 6), intArrayOf(6, 9, 10))
            return CoachReport(
                Method.ROUX, 0, "Primeiro bloco", "Construa o bloco 1x2x3 esquerdo",
                "Junte as peças do bloco na esquerda: canto DLF, canto DBL, aresta DL, FL e BL. " +
                    "Roux é intuitivo aqui — não precisa decorar algoritmo.",
                null,
                hint = "Peças fora do bloco: ${missing.joinToString(", ")}. " +
                    "Uma boa estratégia é resolver um par canto+aresta e depois expandir."
            )
        }
        if (!Predicates.rouxSecondBlockSolved(c)) {
            val missing = blockMissing(c, intArrayOf(4, 7), intArrayOf(4, 8, 11))
            return CoachReport(
                Method.ROUX, 1, "Segundo bloco", "Construa o bloco 1x2x3 direito",
                "Agora o bloco da direita: canto DFR, canto DBR, aresta DR, FR e BR. " +
                    "Mantenha o primeiro bloco intacto.",
                null,
                hint = "Peças fora do bloco: ${missing.joinToString(", ")}."
            )
        }
        if (!Predicates.cmllSolved(c)) {
            val r = recognizer.recognize(c, "cmll")
            return CoachReport(
                Method.ROUX, 2, "CMLL", r?.case?.title ?: "Resolva os cantos (CMLL)",
                "Um algoritmo resolve orientação e permutação dos 4 cantos da última camada, " +
                    "sem mexer nos blocos.",
                r?.formula, alternatives = r?.alternatives ?: emptyList(),
                caseName = r?.case?.title,
                learnSetId = "cmll", learnCaseId = r?.case?.id,
                hint = if (r == null) "Confira se os blocos estão intactos e a última camada para cima." else null
            )
        }
        if (!c.isSolved()) {
            aufStep(c, Method.ROUX, 3, "LSE")?.let { return it }
            val r = recognizer.recognize(c, "lse")
            val eoBad = Predicates.LSE_EDGES.count { c.eo[it] != 0 }
            val substep = when {
                eoBad > 0 -> "4a — orientar as 6 arestas"
                !Predicates.edgeSolved(c, 2) || !Predicates.edgeSolved(c, 0) -> "4b — posicionar UL/UR"
                else -> "4c — resolver a fatia M"
            }
            return CoachReport(
                Method.ROUX, 3, "LSE", r?.case?.title ?: substep,
                "As últimas 6 arestas são resolvidas com M e U. " +
                    "Subpassos: EO (4a), UL/UR (4b) e fatia M (4c).",
                r?.formula, alternatives = r?.alternatives ?: emptyList(),
                caseName = r?.case?.title,
                learnSetId = "lse", learnCaseId = r?.case?.id,
                substeps = listOf("4a EO", "4b UL/UR", "4c M-slice"),
                hint = if (r == null) "Subpasso atual: $substep" else null
            )
        }
        return CoachReport(Method.ROUX, 3, "LSE", "Resolvido", "Roux concluído.", null, solved = true)
    }

    private fun zz(c: CubieCube): CoachReport {
        if (!Predicates.eolineSolved(c)) {
            val sol = StageSolvers.solveEoLine(c)?.joinToString(" ")
            return CoachReport(
                Method.ZZ, 0, "EOLine", "Oriente as arestas e monte a linha",
                "EOLine orienta todas as arestas e posiciona DF/DB. " +
                    "Depois disso, o resto do solve é feito sem rotações.",
                sol,
                hint = if (sol == null) "Estado não reconhecido para EOLine." else
                    "${sol.split(" ").size} movimentos (solução exata para EO + linha)."
            )
        }
        if (!Predicates.zzF2lSolved(c)) {
            val sol = f2l.solve(c, requireEo = true)
            val pairs = (0..3).count { F2lSolver.slotSolved(c, it) }
            return CoachReport(
                Method.ZZ, 1, "ZZF2L", sol?.let { "Insira o par ${F2lSolver.slotName(it.slot)}" } ?: "Monte os blocos",
                "Com as arestas orientadas, os pares podem ser resolvidos com R, U, L e D, " +
                    "sem rotações de cubo.",
                sol?.formula,
                hint = if (sol == null) "Nenhuma solução que preserve EO; tente um par diferente." else
                    "${sol.moveCount} movimentos · EO preservado."
            )
        }
        if (!Predicates.ollSolved(c)) {
            val zbll = recognizer.recognize(c, "zbll")
            if (zbll != null) {
                return CoachReport(
                    Method.ZZ, 2, "ZBLL", zbll.case.title,
                    "Com arestas orientadas e F2L pronto, um único algoritmo resolve a última camada.",
                    zbll.formula, alternatives = zbll.alternatives,
                    caseName = zbll.case.title,
                    learnSetId = "zbll", learnCaseId = zbll.case.id
                )
            }
            val r = recognizer.recognize(c, "oll")
            return CoachReport(
                Method.ZZ, 2, "OCLL", r?.case?.title ?: "Oriente os cantos",
                "Alternativa ao ZBLL: oriente os cantos e depois permute.",
                r?.formula, alternatives = r?.alternatives ?: emptyList(),
                caseName = r?.case?.title
            )
        }
        if (!c.isSolved()) {
            aufStep(c, Method.ZZ, 2, "PLL")?.let { return it }
            val r = recognizer.recognize(c, "pll")
            return CoachReport(
                Method.ZZ, 2, "PLL", r?.case?.title ?: "Permute a última camada",
                "Último passo do ZZ com OCLL/PLL.",
                r?.formula, alternatives = r?.alternatives ?: emptyList(),
                caseName = r?.case?.title
            )
        }
        return CoachReport(Method.ZZ, 2, "LL", "Resolvido", "ZZ concluído.", null, solved = true)
    }

    private fun lbl(c: CubieCube): CoachReport {
        if (!Predicates.crossSolved(c)) {
            val sol = StageSolvers.solveCross(c)?.joinToString(" ")
            return CoachReport(
                Method.LBL, 0, "Cruz", "Monte a cruz de baixo",
                "Coloque as 4 arestas da face de baixo. Não precisa se preocupar com os cantos ainda.",
                sol
            )
        }
        if (!Predicates.bottomLayerSolved(c)) {
            val missing = (4..7).filter { !Predicates.cornerSolved(c, it) }.map { cornerNames[it] }
            return CoachReport(
                Method.LBL, 1, "Cantos da 1ª camada", "Insira os cantos de baixo",
                "Leve cada canto para cima do seu slot e use R U R' U' até encaixar.",
                null,
                hint = "Cantos fora do lugar: ${missing.joinToString(", ")}."
            )
        }
        if (!Predicates.middleLayerSolved(c)) {
            val missing = (8..11).filter { !Predicates.edgeSolved(c, it) }.map { edgeNames[it] }
            return CoachReport(
                Method.LBL, 2, "2ª camada", "Insira as arestas do meio",
                "Use o algoritmo de inserção para levar cada aresta da camada de cima ao meio.",
                null,
                hint = "Arestas fora do lugar: ${missing.joinToString(", ")}."
            )
        }
        if (!Predicates.topCrossSolved(c)) {
            val oriented = (0..3).count { c.eo[it] == 0 }
            return CoachReport(
                Method.LBL, 3, "Cruz do topo", "Oriente as arestas do topo",
                "Forme a cruz na face de cima. " +
                    "Se as duas arestas orientadas estiverem em linha, use F R U R' U' F'; " +
                    "se formarem um L, use f R U R' U' f'; sem nenhuma, faça os dois. " +
                    "O giro de U no começo alinha o caso.",
                topCrossFormula(c),
                hint = "$oriented/4 arestas orientadas."
            )
        }
        if (!Predicates.topFaceSolved(c)) {
            val r = recognizer.recognize(c, "oll")
            return CoachReport(
                Method.LBL, 4, "Face do topo", r?.case?.title ?: "Oriente os cantos do topo",
                "Use Sune/Antisune (ou o OLL correspondente) para deixar a face de cima inteira.",
                r?.formula, alternatives = r?.alternatives ?: emptyList(),
                caseName = r?.case?.title
            )
        }
        if (!c.isSolved()) {
            aufStep(c, Method.LBL, 5, "Última camada")?.let { return it }
            val r = recognizer.recognize(c, "pll")
            return CoachReport(
                Method.LBL, 5, "Última camada", r?.case?.title ?: "Permute a última camada",
                "Agora só falta trocar as peças de lugar. Use o PLL correspondente.",
                r?.formula, alternatives = r?.alternatives ?: emptyList(),
                caseName = r?.case?.title
            )
        }
        return CoachReport(Method.LBL, 5, "Última camada", "Resolvido", "Método iniciante concluído.", null, solved = true)
    }

    /** Final U turn when the whole last layer is done but still misaligned. */
    private fun aufStep(c: CubieCube, method: Method, stageIndex: Int, stageName: String): CoachReport? {
        val turn = (0..2).firstOrNull { c.apply(Moves.base[it]).isSolved() } ?: return null
        return CoachReport(
            method, stageIndex, stageName, "Ajuste final (AUF)",
            "Tudo pronto: falta só girar a face de cima até alinhar com as laterais.",
            Moves.baseAlgs[turn],
        )
    }

    /** Shortest AUF + top-cross algorithm(s) that orient every U edge. */
    private fun topCrossFormula(c: CubieCube): String? {
        val aufs = listOf("", "U", "U2", "U'")
        val line = "F R U R' U' F'"
        val corner = "f R U R' U' f'"
        val dot = aufs.map { auf -> listOf(line, auf, corner).filter { it.isNotEmpty() }.joinToString(" ") }
        val cube = FaceletCube.fromCubie(c)
        for (alg in listOf(line, corner) + dot) for (auf in aufs) {
            val formula = "$auf $alg".trim()
            val after = cube.apply(formula).toCubie()
            if (Predicates.topCrossSolved(after) && Predicates.middleLayerSolved(after)) return formula
        }
        return null
    }

    private fun kociemba(cube: FaceletCube, c: CubieCube): CoachReport {
        val sol = Kociemba.solveBest(cube)
        return CoachReport(
            Method.KOCIEMBA, 0, "Two-phase", "Sequência quase ótima",
            "Solução encontrada pelo algoritmo de Kociemba (two-phase). " +
                "O número de movimentos é próximo do mínimo possível (Deus = 20).",
            sol?.alg(),
            hint = sol?.let { "${it.moveCount} movimentos em ${it.elapsedMs} ms." }
        )
    }

    private fun roadmap(method: Method): CoachReport {
        val stages = method.stages
        return CoachReport(
            method, 0, stages.first().name, "Roadmap do ${method.displayName}",
            "Este método está no catálogo de algoritmos. A lista abaixo mostra a ordem das " +
                "etapas e o que fazer em cada uma; o reconhecimento automático completo está no roteiro.",
            null,
            hint = "Média de ${method.avgMoves} movimentos. Use o catálogo para estudar os algoritmos."
        )
    }

    private fun blockMissing(c: CubieCube, corners: IntArray, edges: IntArray): List<String> {
        val out = ArrayList<String>()
        for (i in corners) if (!Predicates.cornerSolved(c, i)) out += cornerNames[i]
        for (i in edges) if (!Predicates.edgeSolved(c, i)) out += edgeNames[i]
        return out
    }
}
