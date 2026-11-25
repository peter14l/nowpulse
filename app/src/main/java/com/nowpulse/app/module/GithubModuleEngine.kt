package com.nowpulse.app.module

import android.content.Intent
import android.net.Uri
import com.nowpulse.app.NowPulseConst
import com.nowpulse.app.R
import com.nowpulse.app.data.github.RepoPollResult
import com.nowpulse.app.data.github.WorkflowRun
import com.nowpulse.app.util.Fmt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Module 2 — GitHub Actions CI/CD Build Watcher.
 *
 * Polls GET /repos/{owner}/{repo}/actions/runs?per_page=1 at 15s while a run is
 * active and 60s when idle (or immediately via a Refresh button). Renders the job
 * steps as a segmented progress bar and offers an Open Logs action.
 */
class GithubModuleEngine(private val ctx: ModuleContext) : NowBarModuleEngine {

    override val id = ModuleId.GITHUB
    private val _state = MutableStateFlow(ModuleUiState(id = id))
    override val state = _state.asStateFlow()

    @Volatile
    private var running = false
    private var pollJob: Job? = null
    private var prefsJob: Job? = null
    private var cfgActive = 15
    private var cfgIdle = 60
    private var lastRunActive = false
    private var lastUrl: String? = null

    override fun isRunning() = running

    override fun start() {
        if (running) return
        running = true
        prefsJob?.cancel()
        prefsJob = ctx.scope.launch {
            ctx.prefs.data.collect {
                cfgActive = it.githubPollActiveSec
                cfgIdle = it.githubPollIdleSec
            }
        }
        restart()
    }

    override fun stop() {
        running = false
        pollJob?.cancel()
        prefsJob?.cancel()
        prefsJob = null
        _state.value = _state.value.copy(active = false)
    }

    override fun dispatch(actionId: String) {
        when (actionId) {
            NowPulseConst.BTN_REFRESH -> restart()
            NowPulseConst.BTN_OPEN_LOGS -> lastUrl?.let(::openUrl)
            else -> Unit
        }
    }

    private fun restart() {
        pollJob?.cancel()
        pollJob = ctx.scope.launch {
            while (running) {
                doPoll()
                delay((if (lastRunActive) cfgActive else cfgIdle) * 1000L)
            }
        }
    }

    private suspend fun doPoll() {
        val token = ctx.secrets.githubToken
        val repos = ctx.db.githubDao().observeAll().first()
        if (token.isBlank() || repos.isEmpty()) {
            _state.value = _state.value.copy(
                active = false,
                headline = "GitHub Actions",
                subtitle = if (token.isBlank()) "Add a PAT in Setup to begin" else "No repositories configured",
            )
            return
        }

        var chosen: RepoPollResult? = null
        for (repo in repos) {
            val run = ctx.github.latestRun(token, repo.owner, repo.repo).getOrNull()
            val isActive = run != null && (run.status == "in_progress" || run.status == "queued")
            val detail = if (isActive && run != null) {
                ctx.github.detailFor(token, repo.owner, repo.repo, run).getOrNull()
            } else null
            val candidate = RepoPollResult(repo.fullName, run, detail)
            if (isActive) { chosen = candidate; break }
            if (chosen == null) chosen = candidate
        }

        val result = chosen
        val run = result?.run
        if (result == null || run == null) {
            _state.value = _state.value.copy(active = false, headline = "GitHub Actions", subtitle = "No workflow runs yet")
            return
        }

        lastRunActive = run.status == "in_progress" || run.status == "queued"
        lastUrl = run.htmlUrl.ifBlank { null }

        val total = result.detail?.totalSteps ?: 0
        val done = result.detail?.doneSteps ?: 0
        val runningNow = lastRunActive

        val accent = when {
            runningNow -> NowColors.Primary
            run.conclusion == "success" -> NowColors.Green
            run.conclusion == "failure" -> NowColors.Red
            run.conclusion == "cancelled" -> NowColors.Amber
            else -> NowColors.Primary
        }
        val percent = when {
            total > 0 -> (done * 100 / total).coerceIn(0, 100)
            runningNow -> 50
            else -> 100
        }
        val chip = when {
            runningNow && total > 0 -> "⏳ CI: $done/$total"
            runningNow -> "⏳ Building…"
            run.conclusion == "success" -> "✓ Passed"
            run.conclusion == "failure" -> "✗ Failed"
            else -> run.status.replace('_', ' ')
        }
        val statusPrefix = when {
            runningNow -> "⏳"
            run.conclusion == "success" -> "✓"
            run.conclusion == "failure" -> "✗"
            else -> "•"
        }
        val message = run.displayTitle.take(48)
        val subtitle = buildString {
            run.branch?.let { append(it) }
            if (message.isNotBlank()) { if (isNotEmpty()) append(" • "); append(message) }
        }
        val stepLabel = if (total > 0) {
            result.detail?.steps?.firstOrNull { it.status != "completed" }?.name ?: "Finalizing"
        } else "No steps"
        val metrics = listOf(
            NowBarMetric("Repo", result.fullName),
            NowBarMetric("Branch", run.branch ?: "—"),
            NowBarMetric("Step", "$done/$total • $stepLabel"),
            NowBarMetric("Elapsed", run.startedAtEpochMs?.let { Fmt.elapsedShort(it) } ?: "—"),
            NowBarMetric("Status", when { runningNow -> "Running"; run.conclusion == "success" -> "Passed"; else -> run.conclusion ?: "Done" }),
        )

        _state.value = ModuleUiState(
            id = id,
            active = true,
            headline = "$statusPrefix ${run.name.ifBlank { "GitHub Actions" }}",
            chipText = chip,
            subtitle = subtitle,
            percent = percent,
            segments = listOf(NowBarSegment(100, accent)),
            accent = accent,
            metrics = metrics,
            actions = listOf(
                NowBarAction(
                    id = NowPulseConst.BTN_OPEN_LOGS,
                    label = "Open Logs",
                    iconRes = R.drawable.ic_action_open,
                    primary = true,
                    extraUrl = lastUrl,
                ),
                NowBarAction(NowPulseConst.BTN_REFRESH, "Refresh", R.drawable.ic_action_refresh),
            ),
            promoted = runningNow,
        )
    }

    private fun openUrl(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.app.startActivity(intent)
        }
    }
}