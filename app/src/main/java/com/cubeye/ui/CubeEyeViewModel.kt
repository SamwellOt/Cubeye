package com.cubeye.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cubeye.alg.AlgCaseJson
import com.cubeye.alg.AlgRepository
import com.cubeye.alg.CaseRecognizer
import com.cubeye.analysis.CubeMetrics
import com.cubeye.analysis.Metrics
import com.cubeye.cube.FaceletCube
import com.cubeye.cube.Notation
import com.cubeye.method.CoachEngine
import com.cubeye.method.CoachReport
import com.cubeye.method.Method
import com.cubeye.scan.FaceStabilizer
import com.cubeye.scan.Lab
import com.cubeye.scan.LastLayerCapture
import com.cubeye.scan.LastLayerRecognizer
import com.cubeye.scan.LastLayerResult
import com.cubeye.scan.LastLayerStage
import com.cubeye.scan.MultiFrameAssembler
import com.cubeye.scan.MultiFrameSession
import com.cubeye.scan.ScanBuildResult
import com.cubeye.scan.ScanSession
import com.cubeye.solver.Kociemba
import com.cubeye.solver.Scrambles
import com.cubeye.solver.SolveResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.random.Random

sealed interface Screen {
    data object Home : Screen
    data object Scan : Screen
    data object Review : Screen
    data object Analysis : Screen
    data object Learn : Screen
    data class CaseList(val setId: String) : Screen
    data class CaseDetail(val setId: String, val caseId: String) : Screen
    data object Settings : Screen
    data object LastLayer : Screen
    data object MultiScan : Screen
}

enum class MultiPhase { SIDES, UP, DOWN, READY }

class CubeEyeViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("cubeye", android.content.Context.MODE_PRIVATE)

    val repo: AlgRepository by lazy { AlgRepository.fromAssets(app) }
    val coach: CoachEngine by lazy { CoachEngine(repo) }
    val recognizer: CaseRecognizer by lazy { CaseRecognizer(repo) }

    var screen by mutableStateOf<Screen>(Screen.Home)
    private var caseReturn: Screen? = null
    var cube by mutableStateOf(FaceletCube.solved())
    var scanFaces by mutableStateOf<List<Array<Lab>>>(emptyList())
    var scanError by mutableStateOf<String?>(null)
    var scanQuality by mutableStateOf(0.0)

    var solve by mutableStateOf<SolveResult?>(null)
    var metrics by mutableStateOf<CubeMetrics?>(null)
    var report by mutableStateOf<CoachReport?>(null)
    var plan by mutableStateOf<List<CoachReport>>(emptyList())
    var planCalculating by mutableStateOf(false)
    private val planToken = RequestToken()
    var selectedMethod by mutableStateOf(
        Method.entries.firstOrNull { it.id == prefs.getString("method", "cfop") } ?: Method.CFOP
    )
    var analyzing by mutableStateOf(false)
    var analysisError by mutableStateOf<String?>(null)

    var tps by mutableStateOf(prefs.getFloat("tps", 3.5f))
    var learned by mutableStateOf<Set<String>>(prefs.getStringSet("learned", emptySet())?.toSet() ?: emptySet())
    var manualColor by mutableStateOf(0)

    // Last-layer (3 faces) mode -----------------------------------------
    val lastLayer by lazy { LastLayerRecognizer(repo) }
    private val llToken = RequestToken()
    private var llJob: Job? = null
    var llFaces by mutableStateOf<List<Array<Lab>>>(emptyList())
    var llResult by mutableStateOf<LastLayerResult?>(null)
    var llAnalyzing by mutableStateOf(false)
    var llError by mutableStateOf<String?>(null)

    // Video / multi-frame mode ------------------------------------------
    private var multiSession = MultiFrameSession()
    private var multiStabilizer = FaceStabilizer()
    private val multiToken = RequestToken()
    private var multiJob: Job? = null
    private val previewToken = RequestToken()
    private var previewJob: Job? = null
    var multiPreview by mutableStateOf<MultiFrameAssembler.Assembly?>(null)
    var multiPhase by mutableStateOf(MultiPhase.SIDES)
    var multiSideFaces by mutableStateOf<List<Array<Lab>>>(emptyList())
    var multiUp by mutableStateOf<Array<Lab>?>(null)
    var multiDown by mutableStateOf<Array<Lab>?>(null)
    var multiRotateLeft by mutableStateOf(true)
    var multiError by mutableStateOf<String?>(null)
    var multiAssembling by mutableStateOf(false)

    private var lastAnalyzed: FaceletCube? = null

    init {
        viewModelScope.launch(Dispatchers.Default) {
            runCatching { Kociemba.ensureInitialized() }
        }
    }

    // --- navigation --------------------------------------------------

    fun goHome() {
        previewToken.invalidate()
        previewJob?.cancel()
        screen = Screen.Home
    }
    fun openScan() { resetScan(); screen = Screen.Scan }
    fun openLearn() { screen = Screen.Learn }
    fun openSettings() { screen = Screen.Settings }
    fun openReview() {
        if (scanFaces.size == 6) {
            val result = buildScan()
            if (result.cube != null) {
                cube = result.cube
                scanQuality = result.quality
                scanError = result.errors.firstOrNull()
                screen = Screen.Review
            } else {
                scanError = result.errors.firstOrNull() ?: "Não foi possível montar o cubo."
                screen = Screen.Review
            }
        } else {
            screen = Screen.Review
        }
    }
    fun openAnalysis(target: FaceletCube = cube) {
        cube = target
        screen = Screen.Analysis
        analyze(target)
    }
    fun openCase(setId: String, caseId: String) {
        caseReturn = screen
        screen = Screen.CaseDetail(setId, caseId)
    }

    fun backFromCase(setId: String) {
        val back = caseReturn
        caseReturn = null
        if (back != null && back !is Screen.CaseDetail) screen = back else openSet(setId)
    }
    fun openSet(setId: String) { screen = Screen.CaseList(setId) }
    fun openLastLayer() {
        llToken.invalidate()
        llJob?.cancel()
        llFaces = emptyList()
        llResult = null
        llError = null
        llAnalyzing = false
        screen = Screen.LastLayer
    }
    fun openMultiScan() {
        resetMultiScan()
        screen = Screen.MultiScan
    }

    // --- scanning ----------------------------------------------------

    fun addScanFace(samples: Array<Lab>) {
        if (scanFaces.size < 6) {
            scanFaces = scanFaces + listOf(samples)
            scanError = null
        }
    }

    fun removeLastScanFace() {
        if (scanFaces.isNotEmpty()) scanFaces = scanFaces.dropLast(1)
    }

    fun resetScan() {
        scanFaces = emptyList()
        scanError = null
        scanQuality = 0.0
    }

    private fun buildScan(): ScanBuildResult {
        val session = ScanSession()
        scanFaces.forEach { session.addFace(it) }
        return session.build()
    }

    fun finishScan() {
        val result = buildScan()
        result.cube?.let { cube = it }
        scanQuality = result.quality
        scanError = result.errors.firstOrNull()
        screen = Screen.Review
    }

    // --- last layer (3 faces) ----------------------------------------

    fun addLastLayerFace(samples: Array<Lab>) {
        if (llFaces.size < 3) {
            llFaces = llFaces + listOf(samples)
            llResult = null
            llError = null
        }
    }

    fun removeLastLastLayerFace() {
        if (llFaces.isNotEmpty()) {
            llToken.invalidate()
            llJob?.cancel()
            llFaces = llFaces.dropLast(1)
            llResult = null
            llError = null
            llAnalyzing = false
        }
    }

    fun resetLastLayer() {
        llToken.invalidate()
        llJob?.cancel()
        llFaces = emptyList()
        llResult = null
        llError = null
        llAnalyzing = false
    }

    fun analyzeLastLayer() {
        if (llFaces.size != 3) {
            llError = "Capture as três faces (U, F e R) antes de reconhecer."
            return
        }
        val capture = LastLayerCapture(llFaces[0], llFaces[1], llFaces[2])
        val token = llToken.next()
        llJob?.cancel()
        llAnalyzing = true
        llError = null
        llResult = null
        llJob = viewModelScope.launch(Dispatchers.Default) {
            val result = runCatching { lastLayer.recognize(capture) }.getOrElse { e ->
                LastLayerResult(
                    LastLayerStage.UNKNOWN,
                    errors = listOf(e.message ?: "Falha ao reconhecer a última camada."),
                )
            }
            ensureActive()
            withContext(Dispatchers.Main) {
                if (!llToken.isCurrent(token)) return@withContext
                llResult = result
                llAnalyzing = false
            }
        }
    }

    // --- video / multi-frame ------------------------------------------

    fun resetMultiScan() {
        previewToken.invalidate()
        previewJob?.cancel()
        multiPreview = null
        multiToken.invalidate()
        multiJob?.cancel()
        multiSession.reset()
        multiStabilizer.reset()
        multiSideFaces = emptyList()
        multiUp = null
        multiDown = null
        multiPhase = MultiPhase.SIDES
        multiRotateLeft = true
        multiError = null
        multiAssembling = false
    }

    /** True while there is at least one captured face to go back to. */
    val multiCanUndo: Boolean
        get() = multiDown != null || multiUp != null || multiSideFaces.isNotEmpty()

    /**
     * Steps back exactly one capture: the last pole, or the last side face.
     * Unlike [resetMultiScan] this keeps every earlier face, so a single bad
     * frame no longer forces the whole sweep to restart from zero.
     */
    fun undoMultiFace() {
        previewToken.invalidate()
        previewJob?.cancel()
        multiPreview = null
        multiStabilizer.reset()
        multiError = null
        when (multiPhase) {
            MultiPhase.READY -> {
                multiDown = null
                multiPhase = MultiPhase.DOWN
            }
            MultiPhase.DOWN -> {
                multiUp = null
                multiPhase = MultiPhase.UP
            }
            MultiPhase.UP -> {
                multiSession.removeLast()
                multiSideFaces = multiSession.snapshots.map { it.merged() }
                multiPhase = if (multiSideFaces.size >= 4) MultiPhase.UP else MultiPhase.SIDES
            }
            MultiPhase.SIDES -> {
                multiSession.removeLast()
                multiSideFaces = multiSession.snapshots.map { it.merged() }
            }
        }
    }

    /** Called for every throttled camera frame; the stabilizer filters noise. */
    fun offerMultiFrame(samples: Array<Lab>) {
        if (!multiStabilizer.offer(samples)) return
        multiStabilizer.reset()
        acceptMultiObservation(samples, manual = false)
    }

    /** Manual fallback: the user tapped "capturar agora". */
    fun forceMultiCapture(samples: Array<Lab>?) {
        multiStabilizer.reset()
        if (samples == null) {
            multiError = "Não consegui ler uma face limpa. Mostre só uma face, preencha o " +
                "quadrado e evite reflexos."
            return
        }
        acceptMultiObservation(samples, manual = true)
    }

    private fun acceptMultiObservation(samples: Array<Lab>, manual: Boolean) {
        multiError = null
        when (multiPhase) {
            MultiPhase.SIDES -> {
                val index = multiSession.observe(samples)
                if (index == null) {
                    multiError = "Já temos 6 faces acumuladas."
                    return
                }
                multiSideFaces = multiSession.snapshots.map { it.merged() }
                if (multiSideFaces.size >= 4) {
                    multiPhase = MultiPhase.UP
                    multiStabilizer.reset()
                }
            }
            MultiPhase.UP -> {
                if (isNewPole(samples, excluded = multiSideFaces)) {
                    multiUp = samples.copyOf()
                    multiPhase = MultiPhase.DOWN
                    multiStabilizer.reset()
                } else if (manual) {
                    multiError = "Essa cor ainda é de uma face lateral. Vire o cubo para mostrar a face de cima."
                }
            }
            MultiPhase.DOWN -> {
                val up = multiUp
                if (isNewPole(samples, excluded = multiSideFaces + listOfNotNull(up))) {
                    multiDown = samples.copyOf()
                    multiPhase = MultiPhase.READY
                    multiStabilizer.reset()
                    refreshMultiPreview()
                } else if (manual) {
                    multiError = "Essa cor ainda é de uma face lateral ou da face de cima."
                }
            }
            MultiPhase.READY -> Unit
        }
    }

    private fun isNewPole(samples: Array<Lab>, excluded: List<Array<Lab>>): Boolean {
        val centre = samples[4]
        // Compare colour identity (hue), not lightness: the pole capture can be
        // exposed differently from a side capture.
        return excluded.all { it[4].hueDistance(centre) > 22.0 }
    }

    fun setMultiDirection(left: Boolean) {
        if (multiRotateLeft == left) return
        multiRotateLeft = left
        multiPreview = null
        if (multiPhase == MultiPhase.READY) refreshMultiPreview()
    }

    private fun refreshMultiPreview() {
        val sides = multiSideFaces
        val up = multiUp ?: return
        val down = multiDown ?: return
        if (sides.size != 4) return
        val rotateLeft = multiRotateLeft
        val token = previewToken.next()
        previewJob?.cancel()
        previewJob = viewModelScope.launch(Dispatchers.Default) {
            val assembly = MultiFrameAssembler.assemble(sides, up, down, rotateLeft)
            withContext(Dispatchers.Main) {
                if (!previewToken.isCurrent(token) || multiPhase != MultiPhase.READY) return@withContext
                multiPreview = assembly
            }
        }
    }

    fun finishMultiScan() {
        val sides = multiSideFaces
        val up = multiUp
        val down = multiDown
        if (sides.size != 4 || up == null || down == null) {
            multiError = "Ainda faltam faces: ${sides.size}/4 laterais, " +
                (if (up == null) "cima, " else "") +
                (if (down == null) "baixo." else "")
            return
        }
        val preview = multiPreview
        previewToken.invalidate()
        previewJob?.cancel()
        if (preview != null) {
            applyMultiAssembly(preview)
            return
        }
        val token = multiToken.next()
        multiJob?.cancel()
        multiAssembling = true
        multiError = null
        multiJob = viewModelScope.launch(Dispatchers.Default) {
            val assembly = MultiFrameAssembler.assemble(sides, up, down, multiRotateLeft)
            ensureActive()
            withContext(Dispatchers.Main) {
                if (!multiToken.isCurrent(token)) return@withContext
                multiAssembling = false
                if (screen == Screen.MultiScan) applyMultiAssembly(assembly)
            }
        }
    }

    private fun applyMultiAssembly(assembly: MultiFrameAssembler.Assembly) {
        scanFaces = assembly.ordered
        scanQuality = assembly.result.quality
        scanError = assembly.result.errors.firstOrNull()
        assembly.result.cube?.let { cube = it }
        screen = Screen.Review
    }

    // --- analysis ----------------------------------------------------

    fun updateTps(value: Float) {
        tps = value.coerceIn(1f, 12f)
        prefs.edit().putFloat("tps", tps).apply()
    }

    fun setDefaultMethod(method: Method) {
        selectedMethod = method
        prefs.edit().putString("method", method.id).apply()
    }

    fun selectMethod(method: Method) {
        selectedMethod = method
        prefs.edit().putString("method", method.id).apply()
        val c = lastAnalyzed ?: cube
        val token = planToken.next()
        plan = emptyList()
        planCalculating = true
        viewModelScope.launch(Dispatchers.Default) {
            val r = runCatching { coach.analyze(c, method) }.getOrNull()
            withContext(Dispatchers.Main) {
                if (planToken.isCurrent(token)) report = r
            }
            val p = runCatching { coach.plan(c, method) }.getOrDefault(emptyList())
            withContext(Dispatchers.Main) {
                if (planToken.isCurrent(token)) {
                    plan = p
                    planCalculating = false
                }
            }
        }
    }

    fun analyze(target: FaceletCube = cube) {
        lastAnalyzed = target
        analyzing = true
        analysisError = null
        val token = planToken.next()
        plan = emptyList()
        planCalculating = true
        viewModelScope.launch(Dispatchers.Default) {
            runCatching {
                Kociemba.ensureInitialized()
                val result = Kociemba.solveBest(target)
                val m = Metrics.compute(target, result, tps.toDouble())
                val r = coach.analyze(target, selectedMethod)
                withContext(Dispatchers.Main) {
                    if (!planToken.isCurrent(token)) return@withContext
                    solve = result
                    metrics = m
                    report = r
                    analyzing = false
                    if (result == null) analysisError = "Não foi possível resolver este estado. Verifique as cores."
                }
                // The plan re-runs the coach on simulated states; keep it in the
                // background so the current step is already on screen.
                val p = runCatching { coach.plan(target, selectedMethod) }.getOrDefault(emptyList())
                withContext(Dispatchers.Main) {
                    if (!planToken.isCurrent(token)) return@withContext
                    plan = p
                    planCalculating = false
                }
            }.onFailure { e ->
                withContext(Dispatchers.Main) {
                    if (!planToken.isCurrent(token)) return@withContext
                    analyzing = false
                    planCalculating = false
                    analysisError = e.message ?: "Falha ao analisar o cubo."
                }
            }
        }
    }

    fun randomCube() {
        viewModelScope.launch(Dispatchers.Default) {
            val c = Scrambles.randomState(Random(System.nanoTime().toInt()))
            withContext(Dispatchers.Main) {
                cube = c
                screen = Screen.Analysis
                analyze(c)
            }
        }
    }

    fun setCell(face: Int, row: Int, col: Int, color: Int) {
        val stickers = cube.stickers.copyOf()
        stickers[face * 9 + row * 3 + col] = color
        cube = FaceletCube.fromFaces(stickers)
    }

    fun solutionFormula(): String = solve?.alg() ?: ""

    // --- learn catalogue previews ------------------------------------

    private val caseStateCache = HashMap<String, FaceletCube?>()
    private val caseStateAttempted = HashSet<String>()

    /** Cached state for list thumbnails; null while the state was never computed. */
    fun cachedCaseState(setId: String, case: AlgCaseJson): FaceletCube? {
        val key = "$setId/${case.id}"
        return synchronized(caseStateCache) {
            if (key in caseStateAttempted) caseStateCache[key] else null
        }
    }

    /**
     * Representative state of a case before its algorithm runs. Computed at most
     * once per case and reused by the list thumbnails and the detail screen.
     */
    fun caseState(setId: String, case: AlgCaseJson): FaceletCube? {
        val key = "$setId/${case.id}"
        synchronized(caseStateCache) {
            if (key in caseStateAttempted) return caseStateCache[key]
        }
        val computed = runCatching { computeCaseState(setId, case) }.getOrNull()
        synchronized(caseStateCache) {
            caseStateCache[key] = computed
            caseStateAttempted += key
        }
        return computed
    }

    private fun computeCaseState(setId: String, case: AlgCaseJson): FaceletCube? {
        val kind = recognizer.kindFor(setId)
        return if (kind != null) {
            recognizer.stateFor(case, kind)
        } else if (case.setup.isNotBlank()) {
            Notation.applyWithRotationUndo(FaceletCube.solved(), case.setup)
        } else {
            case.primaryAlg?.let { Notation.inverseState(FaceletCube.solved(), it) }
        }
    }

    fun markLearned(id: String) {
        learned = if (id in learned) learned - id else learned + id
        prefs.edit().putStringSet("learned", learned).apply()
    }

    fun resetLearned() {
        learned = emptySet()
        prefs.edit().remove("learned").apply()
    }

    fun applyMoveToCube(move: String) {
        cube = cube.apply(move)
    }
}
