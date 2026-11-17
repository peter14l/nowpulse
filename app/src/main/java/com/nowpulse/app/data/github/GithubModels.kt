package com.nowpulse.app.data.github

/** A single workflow run summary from GET /actions/runs. */
data class WorkflowRun(
    val id: Long,
    val name: String,
    val displayTitle: String,
    val status: String,
    val conclusion: String?,
    val branch: String?,
    val htmlUrl: String,
    val headSha: String?,
    val startedAtEpochMs: Long?,
)

/** A single job step within a run. */
data class JobStep(
    val name: String,
    val status: String,
    val conclusion: String?,
)

/** Full run detail including job steps, for the segmented progress bar. */
data class RunDetail(
    val run: WorkflowRun,
    val steps: List<JobStep>,
) {
    val doneSteps: Int get() = steps.count { it.status == "completed" }
    val totalSteps: Int get() = steps.size
}

/** Result of a poll cycle for one watched repo. */
data class RepoPollResult(
    val fullName: String,
    val run: WorkflowRun?,
    val detail: RunDetail?,
    val error: String? = null,
)