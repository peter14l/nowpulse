package com.nowpulse.app.module

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.core.content.ContextCompat
import com.nowpulse.app.data.db.StepDailyEntity
import com.nowpulse.app.util.Fmt
import com.nowpulse.app.util.StepMath
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Module 6 — Step Goal & Walking Pace Pacer.
 *
 * Uses the low-power hardware TYPE_STEP_COUNTER. Handles the ACTIVITY_RECOGNITION
 * runtime permission, midnight rollover, a rolling 60s cadence window, distance
 * estimation, and goal milestone markers.
 */
class StepsModuleEngine(private val ctx: ModuleContext) : NowBarModuleEngine {

    override val id = ModuleId.STEPS
    private val _state = MutableStateFlow(ModuleUiState(id = id))
    override val state = _state.asStateFlow()

    @Volatile
    private var running = false
    private var ticker: Job? = null
    private var prefsJob: Job? = null
    private var goal = 10_000

    private val sensorManager = ctx.app.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private var stepSensor: Sensor? = null

    private var initialized = false
    private var dayBaseline = 0
    private var currentTotal = 0
    private var lastDayKey: String = LocalDate.now().toString()
    private var pendingDbSteps = 0

    private val samplesLock = Any()
    private val samples = ArrayList<Pair<Long, Int>>()
    private var cadence = 0

    private val sensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            if (event.sensor.type != Sensor.TYPE_STEP_COUNTER) return
            onSteps(event.values[0].toInt())
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    override fun isRunning() = running

    override fun start() {
        if (running) return
        running = true
        prefsJob?.cancel()
        prefsJob = ctx.scope.launch { ctx.prefs.data.collect { goal = it.stepsGoal.coerceAtLeast(100) } }
        ctx.scope.launch { pendingDbSteps = ctx.db.stepDao().byDate(today())?.steps ?: 0 }

        if (hasActivityPermission()) {
            stepSensor = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
            stepSensor?.let {
                sensorManager.registerListener(sensorListener, it, SensorManager.SENSOR_DELAY_NORMAL)
            }
        }
        ticker = ctx.scope.launch {
            while (running) {
                if (stepSensor == null && hasActivityPermission()) {
                    stepSensor = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
                    stepSensor?.let {
                        sensorManager.registerListener(sensorListener, it, SensorManager.SENSOR_DELAY_NORMAL)
                    }
                }
                addSample(System.currentTimeMillis(), currentTotal)
                cadence = computeCadence()
                emit()
                persist()
                delay(5_000L)
            }
        }
        emit()
    }

    override fun stop() {
        running = false
        ticker?.cancel()
        prefsJob?.cancel()
        prefsJob = null
        runCatching { sensorManager.unregisterListener(sensorListener) }
        persist()
        _state.value = _state.value.copy(active = false)
    }

    private fun onSteps(total: Int) {
        val today = today()
        if (lastDayKey != today) {
            lastDayKey = today
            pendingDbSteps = 0
            synchronized(samplesLock) { samples.clear() }
        }
        if (!initialized) {
            initialized = true
            dayBaseline = total - pendingDbSteps
        }
        currentTotal = total
        addSample(System.currentTimeMillis(), total)
        cadence = computeCadence()
        emit()
        persist()
    }

    private fun addSample(timeMs: Long, total: Int) {
        synchronized(samplesLock) {
            samples.add(timeMs to total)
            val cutoff = timeMs - 60_000L
            while (samples.size > 2 && samples[0].first < cutoff) samples.removeAt(0)
        }
    }

    private fun computeCadence(): Int {
        synchronized(samplesLock) {
            if (samples.size < 2) return 0
            val first = samples.first()
            val last = samples.last()
            val dtMin = (last.first - first.first) / 60_000.0
            if (dtMin <= 0.0) return 0
            return ((last.second - first.second) / dtMin).roundToInt().coerceAtLeast(0)
        }
    }

    private fun emit() {
        val granted = hasActivityPermission()
        val steps = if (initialized) (currentTotal - dayBaseline).coerceAtLeast(0) else 0
        val km = StepMath.distanceKm(steps)
        val percent = StepMath.progressPercentBounded(steps, goal)
        val accent = if (percent >= 100) NowColors.Emerald else NowColors.Emerald

        val chip = if (granted) "${Fmt.compactSteps(steps)}" else "No sensor access"
        val headline = if (granted) "$steps Steps  •  ${StepMath.progressPercent(steps, goal)}%" else "Step Goal"
        val subtitle = if (granted) {
            "${StepMath.progressPercent(steps, goal)}% of ${Fmt.compactSteps(goal)}  •  $cadence spm  •  ${"%.2f".format(km)} km"
        } else {
            "Grant Activity Recognition to track steps"
        }
        val metrics = listOf(
            NowBarMetric("Steps", steps.toString()),
            NowBarMetric("Goal", "$goal"),
            NowBarMetric("Cadence", "$cadence spm"),
            NowBarMetric("Distance", "${"%.2f".format(km)} km"),
            NowBarMetric("Remaining", "${(goal - steps).coerceAtLeast(0)}"),
        )
        val alert = if (granted && steps >= goal) "Daily step goal reached" else null

        _state.value = ModuleUiState(
            id = id,
            active = granted && stepSensor != null,
            headline = headline,
            chipText = chip,
            subtitle = subtitle,
            percent = percent,
            segments = listOf(NowBarSegment(100, accent)),
            points = StepMath.milestones(goal),
            accent = NowColors.Emerald,
            metrics = metrics,
            alert = alert,
        )
    }

    private fun persist() {
        if (!initialized) return
        val steps = (currentTotal - dayBaseline).coerceAtLeast(0)
        val entity = StepDailyEntity(
            dateKey = today(),
            steps = steps,
            cadence = cadence,
            goal = goal,
            updatedAt = System.currentTimeMillis(),
        )
        ctx.scope.launch { ctx.db.stepDao().upsert(entity) }
    }

    private fun hasActivityPermission(): Boolean =
        ContextCompat.checkSelfPermission(ctx.app, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

    private fun today(): String = LocalDate.now().toString()
}